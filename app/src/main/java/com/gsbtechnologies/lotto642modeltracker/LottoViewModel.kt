package com.gsbtechnologies.lotto642modeltracker

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gsbtechnologies.lotto642modeltracker.backup.BackupManager
import com.gsbtechnologies.lotto642modeltracker.data.*
import com.gsbtechnologies.lotto642modeltracker.model.*
import com.gsbtechnologies.lotto642modeltracker.network.Pcso642ResultProvider
import com.gsbtechnologies.lotto642modeltracker.network.Pcso642Result
import com.gsbtechnologies.lotto642modeltracker.network.PcsoBrowserImport
import com.gsbtechnologies.lotto642modeltracker.notifications.MajorWinNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class LottoState(
    val draws:List<DrawEntity> = emptyList(),
    val baseline:List<BaselineFrequencyEntity> = emptyList(),
    val runs:List<ModelRunEntity> = emptyList(),
    val tickets:List<TicketEntity> = emptyList(),
    val matches:List<MatchEntity> = emptyList(),
    val signals:List<NumberSignal> = emptyList(),
    val message:String? = null,
    val syncStatus:String? = null,
    val syncing:Boolean = false,
    val busy:Boolean=false
)

class LottoViewModel(app:Application):AndroidViewModel(app) {
    private val db=AppDatabase.get(app)
    private val dao=db.lottoDao()
    private val engine=RecommendationEngine()
    private val backup=BackupManager(app,db)
    private val baselines=BaselineRepository(db)
    private val resultProvider=Pcso642ResultProvider()
    private val syncMutex=Mutex()
    @Volatile private var lastSyncAttemptAt=0L
    private val _state=MutableStateFlow(LottoState(busy=true))
    val state:StateFlow<LottoState> = _state
    private val prefs=app.getSharedPreferences("settings",Context.MODE_PRIVATE)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            SeedData.ensureSeeded(dao)
            // Show saved/local data immediately. The online check happens after this refresh and
            // never blocks access to the app when PCSO or the network is unavailable.
            refresh()
            syncOfficialResults(startup=true)
        }
    }

    suspend fun refresh(message:String?=null) {
        val (draws,baseline)=db.withTransaction {
            val draws=dao.allDraws()
            draws to baselines.refresh()
        }
        _state.value=LottoState(draws,baseline,dao.allRuns(),dao.allTickets(),dao.allMatches(),engine.analyze(draws,baseline),message,_state.value.syncStatus,_state.value.syncing,false)
    }

    fun clearMessage(expected:String?=null) {
        val current=_state.value.message
        if(expected==null || current==expected) _state.value=_state.value.copy(message=null)
    }

    fun refreshOnForeground() {
        if(_state.value.busy || _state.value.syncing || System.currentTimeMillis()-lastSyncAttemptAt<5*60_000L) return
        refreshLatestPcsoResult()
    }

    fun refreshLatestPcsoResult()=viewModelScope.launch(Dispatchers.IO) {
        syncOfficialResults(startup=false)
    }

    private suspend fun syncOfficialResults(startup:Boolean) = syncMutex.withLock {
        lastSyncAttemptAt=System.currentTimeMillis()
        _state.value=_state.value.copy(syncing=true,syncStatus="Checking official PCSO results…")
        try {
            syncOfficialResultsLocked(startup)
        } finally {
            _state.value=_state.value.copy(syncing=false)
        }
    }

    private suspend fun syncOfficialResultsLocked(startup:Boolean) {
        val fetched=runCatching { resultProvider.fetchRecent() }
        if(fetched.isFailure) {
            val error="Could not refresh PCSO results: ${fetched.exceptionOrNull()?.message ?: "network error"}"
            _state.value=_state.value.copy(syncStatus=error)
            refresh(error)
            return
        }

        val results=fetched.getOrDefault(emptyList())
        if(results.isEmpty()) {
            _state.value=_state.value.copy(syncStatus="No recent Lotto 6/42 result was returned. Saved results have been kept.")
            refresh(_state.value.syncStatus)
            return
        }

        applyOfficialResults(results, startup, "PCSO official online")
    }

    fun importBrowserResults(rows:List<String>) {
        _state.value=_state.value.copy(syncing=true,syncStatus="Importing selected PCSO results…")
        viewModelScope.launch(Dispatchers.IO) {
            syncMutex.withLock {
                lastSyncAttemptAt=System.currentTimeMillis()
                try {
                    val results=PcsoBrowserImport.decodeRows(rows)
                    applyOfficialResults(results, false, "PCSO official browser (user imported)")
                } catch(error:Exception) {
                    val message="PCSO import failed: ${error.message ?: "invalid result data"}"
                    _state.value=_state.value.copy(syncStatus=message)
                    refresh(message)
                } finally {
                    _state.value=_state.value.copy(syncing=false)
                }
            }
        }
    }

    private suspend fun applyOfficialResults(results:List<Pcso642Result>, startup:Boolean, source:String) {
        var inserted=0
        var upgraded=0
        var conflicts=0
        var outcomes=0
        var prizeUpdates=0
        var changed=false
        val accepted=mutableListOf<DrawEntity>()

        db.withTransaction {
        // Oldest first keeps scoring and backup/audit behavior deterministic when several draws
        // are caught up in one launch.
        for(result in results.sortedBy { it.drawDate }) {
            val csv=result.numbers.toCsv()
            val existing=dao.drawForDate(result.drawDate)

            // Never silently replace a result that the user already verified manually if the
            // official-page parser returns different numbers. Surface the conflict instead.
            if(existing?.verified==true && existing.numbersCsv!=csv) {
                conflicts++
                continue
            }
            if(existing?.verified==true && existing.numbersCsv==csv) {
                val enriched=existing.withPrizeDetails(result.jackpotCentavos,result.jackpotWinners)
                if(enriched!=existing) {
                    dao.updateDrawPrize(existing.id,enriched.jackpotCentavos,enriched.jackpotWinners)
                    prizeUpdates++
                    changed=true
                }
                continue
            }

            val drawId=dao.insertDraw(
                DrawEntity(
                    id=existing?.id?:0,
                    drawDate=result.drawDate,
                    numbersCsv=csv,
                    source=source,
                    verified=true,
                    createdAt=existing?.createdAt?:System.currentTimeMillis(),
                    jackpotCentavos=result.jackpotCentavos ?: existing?.jackpotCentavos,
                    jackpotWinners=result.jackpotWinners ?: existing?.jackpotWinners
                )
            )
            val draw=dao.drawForDate(result.drawDate)
                ?: DrawEntity(drawId,result.drawDate,csv,source,true)

            // Only a newly accepted/verified result can trigger the loud Bought & Locked alert.
            // A later app launch sees the verified row and will not alert again for the same draw.
            accepted += draw
            if(existing==null) inserted++ else upgraded++
            changed=true
        }
        baselines.refresh()
        }
        // Emit notifications only after result rows and baseline commit together.
        for(draw in accepted) outcomes += scoreDraw(draw, notifyMajorWins=true)

        if(changed && prefs.getBoolean("auto_backup_after_draw",false)) {
            prefs.getString("backup_tree_uri",null)?.let { runCatching { backup.autoBackupToTree(it) } }
        }

        val message=when {
            conflicts>0 -> "PCSO sync updated ${inserted+upgraded} draw(s); $conflicts verified-result conflict(s) were preserved for review"
            inserted+upgraded>0 -> "PCSO sync added/verified ${inserted+upgraded} Lotto 6/42 draw(s) and scored $outcomes ticket outcomes"
            prizeUpdates>0 -> "PCSO jackpot details updated for $prizeUpdates saved draw(s)"
            startup -> null
            else -> "Lotto 6/42 results are already up to date"
        }
        _state.value=_state.value.copy(syncStatus=message ?: "PCSO check completed. Latest saved result: ${dao.allDraws().firstOrNull()?.drawDate ?: "none"}.")
        refresh(message)
    }

    fun generate(lines:Int) = viewModelScope.launch(Dispatchers.IO) {
        _state.value=_state.value.copy(busy=true,message=null)
        val (draws,baseline)=db.withTransaction {
            val draws=dao.allDraws()
            draws to baselines.refresh()
        }
        if(draws.isEmpty()) {
            refresh("No draw history is available")
            return@launch
        }
        val cutoff=draws.first().drawDate
        val target=engine.nextDrawDate(cutoff)
        val n=lines.coerceIn(1,100)
        val runId=dao.insertRun(ModelRunEntity(targetDrawDate=target,modelVersion=MODEL_VERSION,generatedAt=System.currentTimeMillis(),dataCutoff=cutoff,requestedLines=n))
        val model=engine.generatePortfolio(n,draws,baseline,target).mapIndexed { i,l ->
            TicketEntity(modelRunId=runId,lineNumber=i+1,numbersCsv=l.numbers.toCsv(),selectionScore=l.score,strategy=l.strategy)
        }
        val control=engine.randomControl(n,target).mapIndexed { i,l ->
            TicketEntity(modelRunId=runId,lineNumber=i+1,numbersCsv=l.numbers.toCsv(),selectionScore=0.0,strategy="Random control",isRandomControl=true)
        }
        dao.insertTickets(model+control)
        refresh("Generated $n model lines + $n random-control lines for $target")
    }

    fun deleteTickets(selectedIds:Set<Long>)=viewModelScope.launch(Dispatchers.IO) {
        if(selectedIds.isEmpty()) return@launch
        syncMutex.withLock {
            _state.value=_state.value.copy(busy=true,message=null)
            try {
                val deleted=db.withTransaction {
                    val plan=TicketDeletionPlan.create(dao.allTickets(),selectedIds)
                    var removed=0
                    for(batch in plan.batches()) removed+=dao.deleteTicketIds(batch)
                    check(removed==plan.allIds.size) { "Ticket deletion was incomplete; changes were rolled back." }
                    plan.modelIds.size
                }
                refresh(if(deleted==0) "The selected tickets are no longer available" else "Deleted $deleted ticket(s) and their linked comparison records")
            } catch(error:Exception) { refresh("Could not delete tickets: ${error.message}") }
        }
    }

    fun setBought(ticketId:Long,bought:Boolean)=viewModelScope.launch(Dispatchers.IO){
        dao.setBought(ticketId,bought,System.currentTimeMillis())
        refresh(if(bought)"Ticket locked as bought" else "Ticket marked not bought")
    }

    fun saveVerifiedResult(date:String, nums:List<Int>)=viewModelScope.launch(Dispatchers.IO) {
        syncMutex.withLock {
            try {
                // Validate the whole snapshot before any database mutation.
                val draw=db.withTransaction {
                    val existing=dao.drawForDate(date)
                    val candidate=DrawEntity(id=existing?.id?:0,drawDate=date,numbersCsv=nums.toCsv(),source="Manual verified",verified=true,createdAt=existing?.createdAt?:System.currentTimeMillis(),jackpotCentavos=existing?.jackpotCentavos,jackpotWinners=existing?.jackpotWinners)
                    BaselineCalculator.calculate(dao.allDraws().filter{it.drawDate!=date}+candidate)
                    dao.insertDraw(candidate)
                    baselines.refresh()
                    dao.drawForDate(date) ?: error("Result could not be saved")
                }
                val scored=scoreDraw(draw,notifyMajorWins=true)
                if(prefs.getBoolean("auto_backup_after_draw",false)) {
                    prefs.getString("backup_tree_uri",null)?.let { runCatching { backup.autoBackupToTree(it) } }
                }
                refresh("Verified result saved, baseline updated, and $scored ticket outcomes scored")
            } catch(error:Exception) { refresh("Could not save result: ${error.message}") }
        }
    }

    private suspend fun scoreDraw(draw:DrawEntity,notifyMajorWins:Boolean):Int {
        val nums=draw.numbersCsv.toNumbers()
        val runs=dao.runsForDate(draw.drawDate)
        val newMatches=mutableListOf<MatchEntity>()
        for(run in runs) for(ticket in dao.ticketsForRun(run.id)) {
            val matched=ticket.numbersCsv.toNumbers().intersect(nums.toSet()).sorted()
            newMatches += MatchEntity(ticketId=ticket.id,drawId=draw.id,matchCount=matched.size,matchedCsv=matched.toCsv())
            if(notifyMajorWins && ticket.bought && ticket.lockedAt!=null && matched.size>=5) {
                MajorWinNotifier.notifyMatch(getApplication(),matched.size,ticket.lineNumber,matched)
            }
        }
        if(newMatches.isNotEmpty()) dao.insertMatches(newMatches)
        return newMatches.size
    }

    fun backupTo(uri:Uri)=viewModelScope.launch(Dispatchers.IO){
        runCatching{backup.backupToUri(uri)}.onSuccess{refresh("Backup saved")}.onFailure{refresh("Backup failed: ${it.message}")}
    }
    fun restoreFrom(uri:Uri)=viewModelScope.launch(Dispatchers.IO){
        syncMutex.withLock {
            runCatching{backup.restoreFromUri(uri)}.onSuccess{refresh("Backup restored, checksum verified, and baseline updated")}.onFailure{refresh("Restore blocked: ${it.message}")}
        }
    }
    fun setBackupTree(uri:Uri){prefs.edit().putString("backup_tree_uri",uri.toString()).apply();_state.value=_state.value.copy(message="Backup folder selected")}
    fun setAutoBackup(enabled:Boolean){prefs.edit().putBoolean("auto_backup_after_draw",enabled).apply();_state.value=_state.value.copy(message=if(enabled)"Automatic backup after each result enabled" else "Automatic backup disabled")}
    fun autoBackupEnabled()=prefs.getBoolean("auto_backup_after_draw",false)
    fun backupTreeSet()=prefs.contains("backup_tree_uri")
    fun setMajorWin(enabled:Boolean){prefs.edit().putBoolean("major_win_enabled",enabled).apply()}
    fun majorWinEnabled()=prefs.getBoolean("major_win_enabled",true)
    fun setMajorWinSound(uri:Uri?){
        MajorWinNotifier.setSound(getApplication(),uri)
        _state.value=_state.value.copy(message=if(uri==null)"Major Win sound reset to built-in" else "Major Win alert sound changed")
    }
    fun majorWinSoundName()=MajorWinNotifier.selectedSoundName(getApplication())
    fun majorWinExternalSoundUri()=MajorWinNotifier.selectedExternalSoundUri(getApplication())
    fun testMajorWin()=MajorWinNotifier.test(getApplication())
    fun latestRunTickets():List<TicketEntity>{
        val run=_state.value.runs.firstOrNull()?:return emptyList()
        return _state.value.tickets.filter{it.modelRunId==run.id && !it.isRandomControl}.sortedBy{it.lineNumber}
    }
    fun latestTargetDate():String?=_state.value.runs.firstOrNull()?.targetDrawDate ?: _state.value.draws.firstOrNull()?.let{engine.nextDrawDate(it.drawDate)}
}
