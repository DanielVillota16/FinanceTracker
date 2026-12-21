package doug.financetracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import doug.financetracker.domain.usecase.IngestSourceMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import doug.financetracker.domain.model.Transaction
import doug.financetracker.domain.model.TransactionType
import doug.financetracker.data.local.preferences.AppSettings.Chart
import kotlinx.coroutines.flow.first
import org.junit.Test

class ReviewFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun openTab(label: Int) {
        val tab = SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab
        )
        ui.onNode(hasContentDescription(ui.activity.getString(label)) and hasAnyAncestor(tab),
            useUnmergedTree = true).performClick()
    }

    @Test fun spanishReviewAfterRecreation() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest") && android.os.Build.VERSION.SDK_INT >= 33)
        val app = ui.activity.application as FinanceTrackerApp
        val manager = app.getSystemService(android.app.LocaleManager::class.java)
        val original = manager.applicationLocales
        try {
            manager.applicationLocales = android.os.LocaleList.forLanguageTags("es")
            ui.waitUntil(15000) {
                ui.onAllNodesWithContentDescription("Pendientes", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            openTab(R.string.nav_tab_pending)
            ui.onNodeWithText("Revisión pendiente").assertIsDisplayed()
        } finally {
            manager.applicationLocales = original
        }
    }

    @Test fun doubleSave() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val c = app.container
        val vm = doug.financetracker.ui.screens.addtransaction.AddTransactionViewModel(
            null, null, c.transactionRepository, c.tagRepository, c.accountRepository, c.pendingReviewRepository
        )
        val account = runBlocking { c.accountRepository.getAll().first() }
        val before = runBlocking { db.transactionDao().count() }
        ui.runOnIdle {
            vm.onSourceAccountChange(account.id)
            vm.onAmountChange("12345")
            repeat(2) { vm.save() }
        }
        ui.waitUntil(5000) { runBlocking { db.transactionDao().count() > before } }
        ui.runOnIdle { vm.save() }
        assertEquals(before + 1, runBlocking { db.transactionDao().count() })
        assertTrue(app.getString(R.string.settings_reset_phrase_label, "abc").contains("\"abc\""))
    }

    @Test fun nequiEvidence() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val ingest = app.container.ingestSourceMessage
        val pkg = "com.nequi.MobileApp"
        val now = System.currentTimeMillis()
        runBlocking {
            ingest("NOTIFICATION", "co.com.bbva.mb",
                "Ingreso a App BBVA\nBBVA te informa que ingresaste a la App el 2026-12-17 a las 22:27", now)
            assertEquals(0, db.sourceEventDao().count())
            ingest("NOTIFICATION", pkg, "Nequi\nPromociones", now)
            assertEquals(0, db.pendingReviewDao().pendingCount())
            ingest("NOTIFICATION", pkg, "Nequi\nPagaste \$9.300 en TEST", now)
            ingest("SMS", "Nequi", "NEQUI: Pagaste 9.300,00 en TEST", now + 1000)
            val rows = db.pendingReviewDao().findRecentPending(5)
            assertEquals(2, rows.size)
            assertEquals(1, rows.map { it.review.candidateId }.distinct().size)
            ingest("NOTIFICATION", pkg, "Envío de plata exitoso\nTe contamos que el envío de plata por \$8.000 fue exitoso.", now)
            ingest("NOTIFICATION", pkg, "Te enviaron plata por Bre-B\nTe enviaron \$300.000. Entra a tu app y revisa tu saldo.", now)
            ingest("NOTIFICATION", pkg, "Tu plata llegó con éxito 💜\nEnvío exitoso, la plata ya está en el Nequi destino.", now)
            val amounts = db.pendingReviewDao().findRecentPending(6).map {
                app.container.pendingReviewRepository.getItem(it.review.id)?.parsed?.amountPesos
            }
            assertEquals(listOf(300000L, 8000L, 9300L, 9300L), amounts)
            ingest("NOTIFICATION", pkg, "Recibiste \$50.000 de AMIGA", now)
            assertEquals(4, db.pendingReviewDao().findRecentPending(5).map { it.review.candidateId }.distinct().size)
            assertEquals(0, db.transactionDao().count())
        }
        openTab(R.string.nav_tab_pending)
        val title = ui.onNodeWithText(app.getString(R.string.pending_title))
        title.assertIsDisplayed()
        ui.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        title.assertIsNotDisplayed()
        openTab(R.string.nav_tab_pending)
        title.assertIsDisplayed()
    }

    @Test fun pendingBadge() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val c = app.container
        val now = System.currentTimeMillis()
        runBlocking {
            c.ingestSourceMessage("SMS", "Nequi", "NEQUI: Pagaste 9.300 en TEST", now)
            c.ingestSourceMessage("NOTIFICATION", "com.nequi.MobileApp", "Pagaste 9.300 en TEST", now)
            c.appSettings.enableBadge(true)
        }
        ui.waitUntil(5000) { manager.activeNotifications.singleOrNull()?.notification?.number == 1 }
        ui.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
        runBlocking {
            val candidate = db.pendingReviewDao().findRecentPending(1).single().review.candidateId!!
            c.pendingReviewRepository.dismissCandidate(candidate)
        }
        ui.waitUntil(5000) { manager.activeNotifications.isEmpty() }
        ui.onNodeWithText("1", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun customDaysAndEdit() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val day = java.time.LocalDate.of(2026, 2, 28)
        val zone = java.time.ZoneId.of("America/Bogota")
        val range = doug.financetracker.ui.screens.transactions.DayRange.fromPicker(
            day.toEpochDay() * 86400000L, day.plusDays(3).toEpochDay() * 86400000L
        )
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val after = day.plusDays(4).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(!range.contains(start - 1, zone) && range.contains(start, zone))
        assertTrue(range.contains(after - 1, zone) && !range.contains(after, zone))
        ui.onNodeWithText(app.getString(R.string.filter_label_type)).assertDoesNotExist()
        ui.onNodeWithText(app.getString(R.string.date_range)).performClick()
        ui.onNodeWithText(app.getString(R.string.apply_range)).assertIsNotEnabled()
        ui.onNodeWithText(app.getString(R.string.action_cancel)).performClick()
        val repo = app.container.accountRepository
        val old = runBlocking { repo.getAll().first() }
        openTab(R.string.nav_tab_settings)
        val edit = app.getString(R.string.edit_named, old.name)
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription(edit).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription(edit).performClick()
        ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[0].performTextReplacement("Test account")
        ui.onNodeWithText(app.getString(R.string.action_save_changes)).performClick()
        ui.waitUntil(5000) { runBlocking { repo.getById(old.id)?.name == "Test account" } }
        assertEquals(old.remoteId, runBlocking { repo.getById(old.id)?.remoteId })
    }

    @Test fun dailySchedule() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val daily = doug.financetracker.service.DailyBackup
        val scheduler = app.getSystemService(android.app.job.JobScheduler::class.java)
        try {
            repeat(2) { assertTrue(daily.enable(app, "synthetic")) }
            assertTrue(daily.enabled(app, "synthetic"))
            assertTrue(!daily.enabled(app, "different"))
            val job = scheduler.allPendingJobs.single { it.id == daily.ID }
            assertTrue(job.isPersisted && job.isPeriodic)
            assertEquals(86_400_000L, job.intervalMillis)
            assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY, job.networkType)
            assertEquals(0, runBlocking { db.transactionDao().count() })
        } finally {
            daily.disable(app)
        }
        assertEquals(null, scheduler.getPendingJob(daily.ID))
    }

    @Test fun chartOptions() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val c = app.container
        runBlocking {
            assertEquals(Chart.OFF, c.appSettings.chart.first())
            val account = c.accountRepository.getAll().first().id
            c.transactionRepository.create(Transaction(
                type = TransactionType.INCOME, amount = 3250000L,
                dateTime = System.currentTimeMillis() - 7 * 86400000L,
                destinationAccountId = account, counterparty = "Salary"
            ))
            val cats = listOf("Food", "Transport", "Rent")
            val merchants = listOf("Café del Parque", "DiDi", "Casa", "Mercado", "Bus", "Casa")
            listOf(12500L, 18600L, 156000L, 44500L, 97000L, 113200L).forEachIndexed { i, amount ->
                c.transactionRepository.create(Transaction(
                    type = TransactionType.EXPENSE, amount = amount,
                    dateTime = System.currentTimeMillis() - i * 86400000L,
                    sourceAccountId = account, counterparty = merchants[i],
                    tagIds = listOf(c.tagRepository.getOrCreate(cats[i % 3]))
                ))
            }
        }
        fun choose(label: Int, chart: Chart) {
            openTab(R.string.nav_tab_settings)
            ui.onNodeWithText(app.getString(label)).performClick()
            ui.waitUntil(5000) { runBlocking { c.appSettings.chart.first() == chart } }
            openTab(R.string.nav_tab_home)
        }
        choose(R.string.chart_ring, Chart.RING)
        ui.onNodeWithText(app.getString(R.string.chart_categories)).assertExists()
        ui.activityRule.scenario.recreate()
        ui.waitUntil(5000) {
            ui.onAllNodesWithText(app.getString(R.string.chart_categories)).fetchSemanticsNodes().isNotEmpty()
        }
        choose(R.string.chart_bars, Chart.BARS)
        ui.onNodeWithText(app.getString(R.string.chart_time)).assertExists()
        choose(R.string.chart_off, Chart.OFF)
        val filters = ui.onNodeWithContentDescription(app.getString(R.string.filters_toggle))
        val type = ui.onNodeWithText(app.getString(R.string.filter_label_type))
        type.assertDoesNotExist()
        filters.performClick()
        type.assertExists()
        filters.performClick()
        type.assertDoesNotExist()
        // Scrolling past Add must never resize individual transaction cards.
        fun checkCardWidths() {
            val cards = ui.onAllNodes(hasClickAction() and hasText("−", substring = true))
                .fetchSemanticsNodes()
            assertTrue(cards.size >= 2)
            assertEquals(1, cards.map { it.boundsInRoot.width }.distinct().size)
        }
        checkCardWidths()
        val list = ui.onNode(hasScrollToIndexAction())
        fun drag(fraction: Float) = list.performTouchInput {
            down(center)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * fraction / 20), 16L) }
            advanceEventTime(160)
            up()
        }
        drag(-0.32f)
        ui.waitForIdle()
        checkCardWidths()
        val overview = ui.onNodeWithText(app.getString(R.string.overview))
        overview.assertIsNotDisplayed()
        addButton().assertDoesNotExist()
        drag(0.1f)
        addButton().assertIsDisplayed()
        overview.assertIsNotDisplayed()
        openTab(R.string.nav_tab_home)
        overview.assertIsDisplayed()
        addButton().assertIsDisplayed()
        drag(-0.32f)
        addButton().assertDoesNotExist()
        openTab(R.string.nav_tab_pending)
        openTab(R.string.nav_tab_home)
        overview.assertIsDisplayed()
        addButton().assertIsDisplayed()
        val search = ui.onNodeWithContentDescription(app.getString(R.string.search_label))
        search.assertIsNotSelected().performClick()
        search.assertIsSelected()
        ui.onNode(hasSetTextAction()).performTextInput("Casa")
        search.performClick().assertIsSelected()
        search.performClick()
        ui.onNode(hasSetTextAction()).performTextClearance()
        search.performClick().assertIsNotSelected()
        ui.onNodeWithText(app.getString(R.string.chart_time)).assertDoesNotExist()
    }

    @Test fun groupedAmount() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        openAdd()
        ui.onNodeWithText("$").assertIsDisplayed()
        val input = ui.onAllNodes(hasSetTextAction())[0]
        input.performTextInput("5000")
        input.assertTextContains("5,000")
        ui.onNode(hasText(app.getString(R.string.action_add_transaction)) and hasClickAction()).performScrollTo().performClick()
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        ui.waitUntil(5000) { runBlocking { db.transactionDao().count() == 1 } }
        assertEquals(5000L, runBlocking { db.transactionDao().getAllWithTags().single().transaction.amount })
    }

    @Test fun categoryChoice() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val c = app.container
        val name = "Weekend"
        openAdd()
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("5000")
        ui.onNodeWithText(app.getString(R.string.new_category), substring = true).performScrollTo().performClick()
        val inputs = ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        inputs[0].performTextInput(name)
        inputs[1].performTextInput("Car")
        val car = app.getString(R.string.symbol_directionscar)
        ui.onNodeWithContentDescription(car).performScrollTo().performClick()
        ui.onNodeWithText(app.getString(R.string.create_category)).performScrollTo().performClick()
        ui.waitUntil(5000) { runBlocking { c.appSettings.icons.first().values.contains("DirectionsCar") } }
        ui.onNodeWithText(name).assertIsSelected()
        ui.onNode(hasText(app.getString(R.string.action_add_transaction)) and hasClickAction()).performScrollTo().performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText(app.getString(R.string.overview)).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription(car).assertExists()
        ui.activityRule.scenario.recreate()
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription(car).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("DirectionsCar", runBlocking { c.appSettings.icons.first().values.single() })
    }

    private fun addButton() =
        ui.onNodeWithContentDescription(ui.activity.getString(R.string.desc_add_transaction))

    private fun openAdd() {
        addButton().assertIsDisplayed().performClick()
    }

    @Test fun voiceArepa() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        runBlocking { app.container.tagRepository.getOrCreate("Comida") }
        addButton().performTouchInput { longClick() }
        ui.onNodeWithText(app.getString(R.string.voice_system)).performScrollTo().performClick()
        ui.waitUntil(8000) {
            ui.onAllNodesWithText("me gasté 15 000 en una arepa").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onAllNodes(hasSetTextAction())[0].assertTextContains("15,000")
        ui.onNodeWithText("arepa").assertExists()
        ui.onNodeWithText("Comida").assertIsSelected()
        assertEquals(0, runBlocking { db.transactionDao().count() })
    }

    @Test fun voiceEntry() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val c = app.container
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val tag = runBlocking { c.tagRepository.getOrCreate("Transporte") }
        fun count() = runBlocking { db.transactionDao().count() }
        fun dictate() {
            addButton().performTouchInput { longClick() }
            ui.onNodeWithText(app.getString(R.string.voice_system)).performScrollTo().performClick()
            ui.waitUntil(8000) {
                ui.onAllNodesWithText(app.getString(R.string.voice_review))
                    .fetchSemanticsNodes().isNotEmpty() && ui.onAllNodesWithText("15,000").fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("Transporte").assertIsSelected()
        }
        fun save() = ui.onNode(hasText(app.getString(R.string.action_add_transaction)) and hasClickAction())
            .performScrollTo().performClick()
        dictate()
        assertEquals(0, count())
        save()
        ui.waitUntil(5000) { count() == 1 }
        val saved = runBlocking { c.transactionRepository.observeDetails().first().single() }
        assertEquals(15000L, saved.transaction.amount)
        assertEquals("Uber", saved.transaction.counterparty)
        assertEquals("CASH", saved.sourceAccount?.accountType)
        assertEquals(listOf(tag), saved.transaction.tagIds)
        assertEquals("", saved.transaction.description)
        dictate()
        save()
        ui.waitUntil(5000) {
            ui.onAllNodesWithText(app.getString(R.string.voice_duplicate_saved)).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText(app.getString(R.string.action_cancel)).performClick()
        assertEquals(1, count())
    }

    @Test fun voiceWithoutService() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        runBlocking {
            app.container.ingestSourceMessage("NOTIFICATION", "com.nequi.MobileApp",
                "Pagaste \$9.300 en TEST", System.currentTimeMillis())
        }
        addButton().performTouchInput { longClick() }
        ui.onNode(hasSetTextAction()).performTextInput("Pagué 9300 en TEST con Nequi")
        ui.onNodeWithText(app.getString(R.string.voice_review)).performScrollTo().performClick()
        ui.onNode(hasText(app.getString(R.string.action_add_transaction)) and hasClickAction())
            .performScrollTo().performClick()
        ui.waitUntil(5000) {
            ui.onAllNodesWithText(app.getString(R.string.voice_duplicate_pending)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, runBlocking { db.transactionDao().count() })
        ui.onNodeWithText(app.getString(R.string.voice_save_anyway)).performClick()
        ui.waitUntil(5000) { runBlocking { db.transactionDao().count() == 1 } }
        assertEquals(1, runBlocking { db.pendingReviewDao().pendingCount() })
    }

    @Test fun navigateToAdd() {
        openTab(R.string.nav_tab_pending)
        addButton().assertDoesNotExist()
        openTab(R.string.nav_tab_settings)
        addButton().assertDoesNotExist()
        openTab(R.string.nav_tab_home)
        openAdd()
        addButton().assertDoesNotExist()
        ui.onNodeWithText(ui.activity.getString(R.string.add_amount_label)).assertIsDisplayed()
    }

    // Run separately after the emulator console delivers a synthetic bank SMS.
    @Test fun deliveredSmsIsNotReimported() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest"))
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveSms") == "true")
        val app = ui.activity.application as FinanceTrackerApp
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        runBlocking {
            assertEquals(1, db.pendingReviewDao().pendingCount())
            val id = db.pendingReviewDao().findRecentPending(1).single().review.id
            app.container.confirmPendingItem.confirm(id)
            val result = doug.financetracker.service.sms.SmsHistoryImporter.importFromInbox(
                app, app.container.ingestSourceMessage, null,
                sinceMillis = args.getString("since")?.toLong()
            )
            assertEquals(null, result.error)
            assertTrue(result.duplicates > 0)
            assertEquals(0, result.created)
            assertEquals(0, db.pendingReviewDao().pendingCount())
        }
    }

    @Test fun purchaseRequiresExplicitConfirmation() {
        assumeTrue(BuildConfig.APPLICATION_ID.endsWith(".uitest") && BuildConfig.SUPABASE_URL.isBlank())
        val app = ui.activity.application as FinanceTrackerApp
        val container = app.container
        val db = doug.financetracker.data.local.database.FinanceDatabase.get(app)
        val merchant = "TESTSHOP"
        val body = "Bancolombia: Compraste \$29.000,00 en $merchant con tu T.Deb *8494, " +
            "el 21/09/2026 a las 08:27. Estamos cerca"
        val now = System.currentTimeMillis()
        val initial = runBlocking {
            val count = db.transactionDao().count()
            val ingest = container.ingestSourceMessage
            assertTrue(ingest("SMS", "85540", body, now) is IngestSourceMessage.Result.Created)
            assertTrue(ingest("SMS", "85540", body, now) is IngestSourceMessage.Result.Duplicate)
            assertEquals(count, db.transactionDao().count())
            count
        }
        openTab(R.string.nav_tab_pending)
        val confirm = ui.activity.getString(R.string.action_confirm)
        ui.waitUntil(10000) { ui.onAllNodesWithText(confirm).fetchSemanticsNodes().size == 1 }
        ui.onNodeWithText(merchant, substring = true).assertExists()
        ui.onNodeWithText(confirm).performScrollTo().performClick()
        ui.waitUntil(10000) { runBlocking { db.pendingReviewDao().pendingCount() == 0 } }
        runBlocking {
            assertEquals(initial + 1, db.transactionDao().count())
            assertEquals(29000L, db.transactionDao().getAllWithTags().first().transaction.amount)
        }
    }
}
