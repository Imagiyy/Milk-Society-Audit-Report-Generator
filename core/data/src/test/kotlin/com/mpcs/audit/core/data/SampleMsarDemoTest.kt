package com.mpcs.audit.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.backup.RestoreConflictMode
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.security.BuildSecurityConfig
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.engine.CheckIds
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SampleMsarDemoTest {

    private lateinit var context: Context
    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var backupManager: MsarBackupManager
    private lateinit var useCases: AuditWorkspaceUseCases

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "rolling_backups").deleteRecursively()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val protector = JvmTestPinKeyProtector()
        repository = AuditRepository(db, protector, BuildSecurityConfig(isDebugBuild = true))
        backupManager = MsarBackupManager(context, db, repository, protector)
        useCases = AuditWorkspaceUseCases(db, repository, backupManager)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun resolveSampleFile(): File {
        val candidates = listOf(
            File("samples/SAMPLE_000_Demo_Society_2024-25.msar"),
            File("../../samples/SAMPLE_000_Demo_Society_2024-25.msar"),
        )
        return candidates.firstOrNull { it.parentFile?.exists() == true } ?: candidates.last()
    }

    @Test
    fun `sample msar fixture generates cleanly, imports into blank DB, and passes all 10 checks`() = runBlocking {
        val sampleFile = resolveSampleFile()
        if (!sampleFile.exists()) {
            sampleFile.parentFile?.mkdirs()
            val soc = repository.createSociety(
                code = "DEMO 000",
                nameEn = "Demo Sample MPCS (Fake Data Only)",
                nameTa = "மாதிரி பால் சங்கம் (சோதனைத் தரவு மட்டும்)",
            )
            val year = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
            fun h(key: String) = SystemHeadSeeds.deterministicHeadId(soc.id, key)

            val customTransportHead = useCases.createManualHead(
                societyId = soc.id,
                nameEn = "Feed Transport Aid (Demo)",
                nameTa = "தீவன போக்குவரத்து உதவி (மாதிரி)",
                primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
                aliases = listOf("transport", "theevana"),
            )

            // Opening Assets = Opening Liabilities = ₹5,00,000.00
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.CASH_OB, Money.ofRupees(10_000))
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.BANK_OB, Money.ofRupees(1_50_000))
            useCases.saveFixedDeposit(
                FixedDeposit(
                    id = "demo-fd-1",
                    yearId = year.id,
                    headId = h(SystemHeadKeys.SCH8_FIXED_DEPOSIT),
                    bankName = "Demo District Co-op Bank",
                    fdNumber = "FD-DEMO-101",
                    ob = Money.ofRupees(1_20_000),
                    placed = Money.ofRupees(30_000),
                    matured = Money.ofRupees(15_000),
                ),
            )
            useCases.saveStockItem(
                StockItem(
                    id = "demo-stk-op",
                    yearId = year.id,
                    headId = h(SystemHeadKeys.SCH1_CLEANING_MATERIALS),
                    nameEn = "Cans & Feed (Opening Demo)",
                    nameTa = "பால் கான் & தீவனம் (தொடக்க மாதிரி)",
                    quantityScaled = 100_00L,
                    rate = Money.ofRupees(100),
                    value = Money.ofRupees(10_000),
                    isOverrideValue = false,
                    isOpening = true,
                ),
            )
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.FIXED_ASSETS_OB, Money.ofRupees(80_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(70_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(50_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), Money.ofRupees(10_000))

            useCases.saveScalarOpeningBalance(year.id, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(1_00_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), Money.ofRupees(1_60_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_BUILDING_FUND), Money.ofRupees(30_000))
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.UNDIVIDED_PROFIT_OB, Money.ofRupees(1_00_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_COOP_RD_FUND), Money.ofRupees(10_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Money.ofRupees(5_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(60_000))
            useCases.upsertHeadOpeningBalance(null, year.id, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_EPF), Money.ofRupees(5_000))
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.PROVISIONS_OB, Money.ofRupees(20_000))
            useCases.saveScalarOpeningBalance(year.id, OpeningKind.OTHER_LIABILITIES_OB, Money.ofRupees(10_000))

            // Prior-year comparatives (strictly consistent with Opening Balances so Check #7 passes)
            val priorLines = listOf(
                PriorYearStatementLine("pr-rc-1", year.id, PriorStatementType.RC_RECEIPTS, null, "rc_rec_cash_ob", "Opening Balance – Cash in hand", "தொடக்க இருப்பு – கைரொக்கம்", 1, Money.ofRupees(8_000)),
                PriorYearStatementLine("pr-rc-2", year.id, PriorStatementType.RC_CHARGES, null, "rc_chg_cash_cb", "Closing Balance – Cash in hand", "இறுதி இருப்பு – கைரொக்கம்", 1, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-tr-1", year.id, PriorStatementType.TRADING_EXPENDITURE, null, "tr_gross_profit", "Gross Profit c/d", "மொத்த இலாபம்", 1, Money.ofRupees(1_20_000)),
                PriorYearStatementLine("pr-tr-2", year.id, PriorStatementType.TRADING_INCOME, null, "tr_sales", "Sales", "விற்பனை", 1, Money.ofRupees(10_50_000)),
                PriorYearStatementLine("pr-pl-1", year.id, PriorStatementType.PL_EXPENDITURE, null, "pl_net_profit", "Net Profit c/d", "நிகர இலாபம்", 1, Money.ofRupees(45_000)),
                PriorYearStatementLine("pr-pl-2", year.id, PriorStatementType.PL_INCOME, null, "pl_gross_profit_bd", "Gross Profit b/d", "மொத்த இலாபம்", 1, Money.ofRupees(1_20_000)),
                PriorYearStatementLine("pr-bsl-sc", year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_SHARE_CAPITAL, "Share Capital", "பங்கு மூலதனம்", 1, Money.ofRupees(1_00_000)),
                PriorYearStatementLine("pr-bsl-rf", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_RESERVE_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_RESERVE_FUND), "Reserve Fund", "காப்புநிதி", 2, Money.ofRupees(1_60_000)),
                PriorYearStatementLine("pr-bsl-bf", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_BUILDING_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_BUILDING_FUND), "Building Fund", "கட்டிட நிதி", 3, Money.ofRupees(30_000)),
                PriorYearStatementLine("pr-bsl-rd", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_COOP_RD_FUND), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_COOP_RD_FUND), "Co-op R&D Fund", "கூட்டுறவு ஆராய்ச்சி நிதி", 4, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-bsl-ed", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), "Co-op Education Fund", "கூட்டுறவு கல்வி நிதி", 5, Money.ofRupees(5_000)),
                PriorYearStatementLine("pr-bsl-cm", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), "Milk purchase payable", "பால் கொள்முதல் கொடுக்க வேண்டியது", 6, Money.ofRupees(60_000)),
                PriorYearStatementLine("pr-bsl-ce", year.id, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_EPF), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_EPF), "EPF", "EPF", 7, Money.ofRupees(5_000)),
                PriorYearStatementLine("pr-bsl-pr", year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_PROVISIONS, "Provisions", "ஒதுக்கீடுகள்", 8, Money.ofRupees(20_000)),
                PriorYearStatementLine("pr-bsl-up", year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER, "Undivided Profit of earlier years", "முந்தைய ஆண்டு பிரிக்கப்படாத இலாபம்", 9, Money.ofRupees(55_000)),
                PriorYearStatementLine("pr-bsl-np", year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR, "Net Profit of the year", "நடப்பு ஆண்டு நிகர இலாபம்", 10, Money.ofRupees(45_000)),
                PriorYearStatementLine("pr-bsl-ol", year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_OTHER_LIABILITIES, "Other liabilities", "பிற பொறுப்புகள்", 11, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-bsa-cash", year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash in hand", "கைரொக்கம்", 1, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-bsa-bank", year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_AT_BANK, "Cash at bank", "வங்கி ரொக்கம்", 2, Money.ofRupees(1_50_000)),
                PriorYearStatementLine("pr-bsa-fd", year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_DEPOSITS, "Fixed Deposits", "நிரந்தர வைப்புத் தொகைகள்", 3, Money.ofRupees(1_20_000)),
                PriorYearStatementLine("pr-bsa-du", year.id, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_UNION_MILK_SALES), "Union milk sales", "ஒன்றிய பால் விற்பனை", 4, Money.ofRupees(70_000)),
                PriorYearStatementLine("pr-bsa-dcf", year.id, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_CATTLE_FEED), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 5, Money.ofRupees(50_000)),
                PriorYearStatementLine("pr-bsa-dma", year.id, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), "Member advance", "உறுப்பினர் முன்பணம்", 6, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-bsa-stk", year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CLOSING_STOCK, "Closing Stock", "இறுதி இருப்பு சரக்கு", 7, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-bsa-fa", year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET, "Fixed Assets (net)", "நிரந்தர சொத்துக்கள் (நிகர)", 8, Money.ofRupees(80_000)),
            )
            priorLines.forEach { useCases.savePriorStatementLine(it) }

            // Milk Purchases & Sales
            useCases.saveMilkPurchase(MilkPurchase("demo-mp-cow", year.id, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(24_000_00L), Money.ofRupees(8_40_000)))
            useCases.saveMilkPurchase(MilkPurchase("demo-mp-buf", year.id, h(SystemHeadKeys.MILK_PURCHASE_BUFFALO), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(3_000_00L), Money.ofRupees(1_60_000)))

            useCases.saveMilkSale(MilkSale("demo-ms-loc", year.id, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(2_500_00L), Money.ofRupees(1_10_000)))
            useCases.saveMilkSale(MilkSale("demo-ms-ucow", year.id, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(21_500_00L), Money.ofRupees(9_46_000)))
            useCases.saveMilkSale(MilkSale("demo-ms-ubuf", year.id, MilkSaleType.UNION_BUFFALO, h(SystemHeadKeys.MILK_SALE_UNION_BUFFALO), null, null, Litres(2_800_00L), Money.ofRupees(1_64_000)))
            useCases.saveMilkSale(MilkSale("demo-ms-free", year.id, MilkSaleType.STAFF_FREE, h(SystemHeadKeys.MILK_SALE_STAFF_FREE), null, null, Litres(200_00L), Money.ofRupees(8_000)))

            // Union Calc: 70k + 1110k - 80k - (120k + 12k + 11k - 10k) + 18k = 9,85,000
            useCases.saveUnionPendingDue(year.id, Money.ofRupees(80_000))
            useCases.saveUnionLine(UnionLine("demo-ul-cf", year.id, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(1_20_000)))
            useCases.saveUnionLine(UnionLine("demo-ul-ln2", year.id, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), Money.ofRupees(12_000)))
            useCases.saveUnionLine(UnionLine("demo-ul-anna", year.id, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), Money.ofRupees(11_000), splitNumerator = 10, splitDenominator = 11, memberHeadId = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), societyHeadId = h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)))
            useCases.saveUnionLine(UnionLine("demo-ul-pend-cf", year.id, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(10_000)))
            useCases.saveUnionLine(UnionLine("demo-ul-bmc", year.id, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), Money.ofRupees(18_000)))

            // Bank Entries
            useCases.saveBankEntry(BankEntry("demo-bk-uni", year.id, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money.ofRupees(9_85_000), note = "Demo Union NEFT Settlement"))
            useCases.saveBankEntry(BankEntry("demo-bk-dep", year.id, BankSide.CREDIT, BankCategory.C_CASH_DEPOSIT, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(90_000)))
            useCases.saveBankEntry(BankEntry("demo-bk-int", year.id, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money.ofRupees(4_500)))
            useCases.saveBankEntry(
                BankEntry(
                    id = "demo-bk-rev",
                    yearId = year.id,
                    side = BankSide.CREDIT,
                    category = BankCategory.C_PAYMENT_RETURNED_ERROR,
                    headId = h(SystemHeadKeys.SCH2_SALARY),
                    customTargetSchedule = ScheduleId.SCH_2_EC_EXPENSES,
                    customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                    amount = Money.ofRupees(2_000),
                    note = "Sample error reversal",
                ),
            )
            useCases.saveBankEntry(BankEntry("demo-bk-wd", year.id, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(9_90_000)))
            useCases.saveBankEntry(BankEntry("demo-bk-com", year.id, BankSide.DEBIT, BankCategory.D_BANK_COMMISSION, h(SystemHeadKeys.SCH2_BANK_COMMISSION), amount = Money.ofRupees(1_500)))

            // Day Book Entries
            useCases.saveDayBookEntry(DayBookEntry("demo-db-sc", year.id, DayBookPart.RECEIPT, DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(10_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-pv", year.id, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(SystemHeadKeys.SCH3_PAISA_VARAVU), amount = Money.ofRupees(6_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-cf-rec", year.id, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(1_35_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-ma-rec", year.id, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), amount = Money.ofRupees(10_000)))

            useCases.saveDayBookEntry(DayBookEntry("demo-db-cln", year.id, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CLEANING_MATERIALS), amount = Money.ofRupees(8_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-sal", year.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(72_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-rent", year.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SOCIETY_RENT), amount = Money.ofRupees(18_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-aud", year.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_AUDIT_FEES), amount = Money.ofRupees(3_500)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-trn", year.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, customTransportHead.id, amount = Money.ofRupees(2_500)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-cf-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID, h(SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(10_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-mk-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(9_80_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-epf-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_EPF), amount = Money.ofRupees(5_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-bmc-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), amount = Money.ofRupees(12_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-rd-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_COOP_RD_FUND), amount = Money.ofRupees(10_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-edu-pd", year.id, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), amount = Money.ofRupees(5_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-bf-use", year.id, DayBookPart.PAYMENT, DayBookCategory.P2I_FUNDS_UTILISED, h(SystemHeadKeys.SCH7_BUILDING_FUND), amount = Money.ofRupees(5_000)))
            useCases.saveDayBookEntry(DayBookEntry("demo-db-fa", year.id, DayBookPart.PAYMENT, DayBookCategory.P2J_FIXED_ASSET_PURCHASED, h(SystemHeadKeys.FIXED_ASSETS), amount = Money.ofRupees(15_000)))

            // Schedule 1–3 Year-End Dues & Schedule 6 Allocations (ΣB = ₹80,000 <= ₹1,00,000)
            useCases.saveScheduleDueColB(year.id, ScheduleId.SCH_1_TRADING_EXPENSES, h(SystemHeadKeys.SCH1_CLEANING_MATERIALS), Money.ofRupees(1_000))
            useCases.saveScheduleDueColB(year.id, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_AUDIT_FEES), Money.ofRupees(4_000))
            useCases.saveScheduleDueColB(year.id, ScheduleId.SCH_3_MISC_INCOME, h(SystemHeadKeys.SCH3_FD_INTEREST), Money.ofRupees(3_000))

            useCases.saveSchedule6Row(Schedule6Row("demo-s6-rf", year.id, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, 2_500L, Sch6HeadType.RETAINED))
            useCases.saveSchedule6Row(Schedule6Row("demo-s6-rd", year.id, h(SystemHeadKeys.SCH6_COOP_RD_FUND), Sch6EntryMode.AMOUNT, Money.ofRupees(5_000).paise, Sch6HeadType.PAYABLE))
            useCases.saveSchedule6Row(Schedule6Row("demo-s6-edu", year.id, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Sch6EntryMode.AMOUNT, Money.ofRupees(2_000).paise, Sch6HeadType.PAYABLE))
            useCases.saveSchedule6Row(Schedule6Row("demo-s6-eb", year.id, h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(18_000).paise, Sch6HeadType.PAYABLE))
            useCases.saveSchedule6Row(Schedule6Row("demo-s6-div", year.id, h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), Sch6EntryMode.AMOUNT, Money.ofRupees(30_000).paise, Sch6HeadType.PAYABLE))

            // Sample LF Numbers
            useCases.saveScheduleLfNumber(year.id, ScheduleId.SCH_1_TRADING_EXPENSES, h(SystemHeadKeys.SCH1_CLEANING_MATERIALS), "LF-1")
            useCases.saveScheduleLfNumber(year.id, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), "LF-1")
            useCases.saveScheduleLfNumber(year.id, ScheduleId.SCH_4_SUNDRY_CREDITORS, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), "LF-1")
            useCases.saveScheduleLfNumber(year.id, ScheduleId.SCH_5_SUNDRY_DEBTORS, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), "LF-1")

            // Closing Stock & Manual Adjustments
            useCases.saveStockItem(
                StockItem(
                    id = "demo-stk-cl",
                    yearId = year.id,
                    headId = h(SystemHeadKeys.SCH1_CLEANING_MATERIALS),
                    nameEn = "Cans & Feed (Closing Demo)",
                    nameTa = "பால் கான் & தீவனம் (இறுதி மாதிரி)",
                    quantityScaled = 120_00L,
                    rate = Money.ofRupees(100),
                    value = Money.ofRupees(12_000),
                    isOverrideValue = false,
                    isOpening = false,
                ),
            )
            useCases.saveManualAdjustments(
                ManualAdjustments(
                    yearId = year.id,
                    depreciation = Money.ofRupees(8_000),
                    otherProvisions = Money.ofRupees(5_000),
                    otherLiabilities = Money.ZERO,
                ),
            )

            sampleFile.outputStream().use { out ->
                backupManager.exportYearToMsar(year.id, out, password = null)
            }
        }

        // Verify the checked-in .msar file directly via inspectMsar + restore into a clean DB + AuditEngine
        assertTrue("Sample .msar file must exist at ${sampleFile.absolutePath}", sampleFile.exists())
        val rawBytes = sampleFile.readBytes()
        val preview = backupManager.inspectMsar(ByteArrayInputStream(rawBytes))
        assertEquals("DEMO 000", preview.manifest.societyCode)
        assertEquals("2024-25", preview.manifest.yearLabel)
        assertTrue(preview.bundle.input.society.nameEn.contains("Fake Data", ignoreCase = true))

        // Restore into a separate clean in-memory DB to mimic fresh phone import
        val importDb = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val importRepo = AuditRepository(importDb, JvmTestPinKeyProtector(), BuildSecurityConfig(isDebugBuild = true))
            val importBackup = MsarBackupManager(context, importDb, importRepo, JvmTestPinKeyProtector())
            val importPreview = importBackup.inspectMsar(ByteArrayInputStream(rawBytes))
            assertFalse(importPreview.hasConflict)

            val importedYear = importBackup.restoreFromPreview(importPreview, RestoreConflictMode.CREATE_NEW_OR_COPY)
            val result = AuditEngine.compute(importRepo.loadAuditInput(importedYear.id))

            assertTrue(
                "Sample .msar must pass all blocking checks for ready PDF/Excel phone testing; failures: " +
                    result.checkReport.items.filter { it.status == CheckStatus.FAIL }.joinToString { "${it.checkId}:${it.messageEn}" },
                result.checkReport.canExportFinalReport,
            )
            assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_1_RC_BALANCE }.status)
            assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
            assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_6_BS_BALANCE }.status)
            assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)
            assertEquals(Money.ofRupees(20_000), result.dayBookCashCb)
            assertEquals(Money.ofRupees(2_40_000), result.bankCb)
            assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
            assertEquals(result.bsLiabilitiesTotal, result.bsAssetsTotal)
        } finally {
            importDb.close()
        }
    }
}
