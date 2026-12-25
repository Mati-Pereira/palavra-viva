package com.palavraviva.app

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.palavraviva.app.data.bible.BibleImporter
import com.palavraviva.app.data.local.AppDatabase
import com.palavraviva.app.data.prefs.ReminderPrefs
import com.palavraviva.app.data.repositories.BibleRepository
import com.palavraviva.app.data.repositories.HighlightRepository
import com.palavraviva.app.data.repositories.LibraryRepository
import com.palavraviva.app.data.repositories.PlanRepository
import com.palavraviva.app.data.repositories.ProgressRepository
import com.palavraviva.app.data.repositories.StudyRepository
import com.palavraviva.app.data.study.StudyDatabase
import com.palavraviva.app.notification.NotificationScheduler
import com.palavraviva.app.widget.VerseOfDayGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Application do Palavra Viva: inicializa o banco e os repositórios em
 * [onCreate] (acesso global via companion object) e dispara a semente do
 * primeiro início em um escopo próprio com [SupervisorJob].
 */
class PalavraVivaApp : Application() {

    override fun onCreate() {
        super.onCreate()

        database = AppDatabase.build(this)
        bibleRepository = BibleRepository(database)
        planRepository = PlanRepository(database)
        progressRepository = ProgressRepository(database)
        highlightRepository = HighlightRepository(database)
        studyRepository = StudyRepository(StudyDatabase.build(this), database)
        libraryRepository = LibraryRepository(database)

        // Primeiro início: importa assets/bible/*.json, semeia os planos.
        // Ao final, atualiza o widget para trocar o fallback pelo versículo real.
        applicationScope.launch {
            BibleImporter.seed(this@PalavraVivaApp, database)
            runCatching { VerseOfDayGlanceWidget.updateAll(this@PalavraVivaApp) }
        }

        // Versões antigas guardavam chaves de API de IA; o app não as usa mais.
        applicationScope.launch {
            File(filesDir, "datastore/ai_study.preferences_pb").delete()
        }

        // Notificação diária (WorkManager), respeitando o toggle dos Ajustes.
        applicationScope.launch {
            if (ReminderPrefs.enabled(this@PalavraVivaApp).first()) {
                NotificationScheduler.ensureScheduled(this@PalavraVivaApp)
            }
        }
    }

    companion object {
        /** Trabalho que precisa terminar mesmo se a tela for fechada (gravações, importação). */
        val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        lateinit var database: AppDatabase
            private set
        lateinit var bibleRepository: BibleRepository
            private set
        lateinit var planRepository: PlanRepository
            private set
        lateinit var progressRepository: ProgressRepository
            private set
        lateinit var highlightRepository: HighlightRepository
            private set
        lateinit var studyRepository: StudyRepository
            private set
        lateinit var libraryRepository: LibraryRepository
            private set
    }
}
