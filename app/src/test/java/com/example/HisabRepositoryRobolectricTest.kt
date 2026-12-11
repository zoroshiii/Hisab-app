package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.hisab.data.db.HisabDatabase
import com.example.hisab.data.prefs.SecurityAndPrefsStore
import com.example.hisab.data.repo.HisabRepository
import com.example.hisab.domain.LedgerCalculator
import com.example.hisab.model.DefaultPlatformCatalog
import com.example.hisab.model.OrderStatus
import com.example.hisab.model.ParseOutcome
import com.example.hisab.model.UserEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HisabRepositoryRobolectricTest {

    private lateinit var db: HisabDatabase
    private lateinit var repo: HisabRepository
    private val uid = "test_rider_uid"

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = HisabRepository(db.hisabDao(), SecurityAndPrefsStore(context))
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `pidge notification lifecycle updates single order, prevents duplicates, and excludes cancelled`() = runTest {
        val dao = db.hisabDao()
        dao.insertUser(UserEntity(id = uid, name = "Test Rider", email = "rider@example.com", passwordHash = "x", passwordSalt = "y"))
        repo.ensureUserSeeded(uid)
        val pidgeConfig = DefaultPlatformCatalog.defaultsForUser(uid).first { it.platformName == "Pidge" }

        // 1. Assigned (Pending)
        repo.processIncomingNotification(
            userId = uid,
            packageName = "com.pidge.rider",
            title = "Pidge Task Assigned",
            text = "New order #PDG-7701 assigned. Estimated fare ₹110.",
            config = pidgeConfig
        )
        assertEquals(1, dao.getOrdersSync(uid).size)
        assertEquals(0, dao.getConfirmedPayoutsSync(uid).size)

        // 2. Delivered with verified payout -> transitions existing row, creates 1 confirmed payout + allocations
        repo.processIncomingNotification(
            userId = uid,
            packageName = "com.pidge.rider",
            title = "Pidge Order Delivered",
            text = "Order #PDG-7701 delivered. Rider payout ₹115 credited.",
            config = pidgeConfig
        )
        val ordersAfterConfirm = dao.getOrdersSync(uid)
        assertEquals(1, ordersAfterConfirm.size)
        assertEquals(OrderStatus.CONFIRMED.name, ordersAfterConfirm.first().status)
        assertEquals(1, dao.getConfirmedPayoutsSync(uid).size)
        assertEquals(115.0, dao.getConfirmedPayoutsSync(uid).first().amount, 0.01)

        // 3. Duplicate delivery notification -> skipped, payout still 1 row
        val dupRes = repo.processIncomingNotification(
            userId = uid,
            packageName = "com.pidge.rider",
            title = "Pidge Order Delivered",
            text = "Order #PDG-7701 delivered. Rider payout ₹115 credited.",
            config = pidgeConfig
        )
        assertEquals(ParseOutcome.DUPLICATE_SKIPPED, dupRes.outcome)
        assertEquals(1, dao.getOrdersSync(uid).size)
        assertEquals(1, dao.getConfirmedPayoutsSync(uid).size)

        // 4. Subsequent cancellation -> removes confirmed payout & allocations, 0 income
        repo.processIncomingNotification(
            userId = uid,
            packageName = "com.pidge.rider",
            title = "Pidge Order Cancelled",
            text = "Order #PDG-7701 cancelled.",
            config = pidgeConfig
        )
        assertEquals(0, dao.getConfirmedPayoutsSync(uid).size)
        assertEquals(0, dao.getBudgetAllocationsSync(uid).size)
        val dash = LedgerCalculator.buildDashboard(
            orders = dao.getOrdersSync(uid),
            payouts = dao.getConfirmedPayoutsSync(uid),
            expenses = emptyList(),
            allocations = dao.getBudgetAllocationsSync(uid),
            allocationRules = dao.getAllocationRulesSync(uid),
            bills = emptyList(),
            billPayments = emptyList(),
            debts = emptyList(),
            debtRepayments = emptyList()
        )
        assertEquals(0.0, dash.confirmedEarningsTotal, 0.01)
        assertEquals(1, dash.cancelledOrdersCount)
    }

    @Test
    fun `manual correction updates unverified order and writes audit log`() = runTest {
        val dao = db.hisabDao()
        dao.insertUser(UserEntity(id = uid, name = "Test Rider", email = "rider@example.com", passwordHash = "x", passwordSalt = "y"))
        repo.ensureUserSeeded(uid)
        val pidgeConfig = DefaultPlatformCatalog.defaultsForUser(uid).first { it.platformName == "Pidge" }

        repo.processIncomingNotification(
            userId = uid,
            packageName = "com.pidge.rider",
            title = "Pidge COD Order",
            text = "Order #PDG-9001 delivered. Collect COD ₹520.",
            config = pidgeConfig
        )
        val order = dao.getOrdersSync(uid).first()
        assertEquals(OrderStatus.DELIVERED_UNVERIFIED.name, order.status)
        assertEquals(0, dao.getConfirmedPayoutsSync(uid).size)

        repo.verifyOrCorrectOrder(uid, order, OrderStatus.CONFIRMED, 78.0, "Entered actual rider payout")
        assertEquals(1, dao.getConfirmedPayoutsSync(uid).size)
        assertEquals(78.0, dao.getConfirmedPayoutsSync(uid).first().amount, 0.01)
        assertEquals(1, dao.getCorrectionLogsSync(uid).size)
    }
}
