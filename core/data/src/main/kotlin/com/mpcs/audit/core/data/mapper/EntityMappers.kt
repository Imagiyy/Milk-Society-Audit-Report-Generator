package com.mpcs.audit.core.data.mapper

import com.mpcs.audit.core.data.db.AppSettingsEntity
import com.mpcs.audit.core.data.db.AuditYearEntity
import com.mpcs.audit.core.data.db.BankEntryEntity
import com.mpcs.audit.core.data.db.DayBookEntryEntity
import com.mpcs.audit.core.data.db.FixedDepositEntity
import com.mpcs.audit.core.data.db.HeadEntity
import com.mpcs.audit.core.data.db.ManualAdjustmentsEntity
import com.mpcs.audit.core.data.db.MilkPurchaseEntity
import com.mpcs.audit.core.data.db.MilkSaleEntity
import com.mpcs.audit.core.data.db.OpeningBalanceEntity
import com.mpcs.audit.core.data.db.PriorYearStatementLineEntity
import com.mpcs.audit.core.data.db.Schedule6RowEntity
import com.mpcs.audit.core.data.db.ScheduleInputEntity
import com.mpcs.audit.core.data.db.ScheduleRowConfigEntity
import com.mpcs.audit.core.data.db.SocietyEntity
import com.mpcs.audit.core.data.db.StockItemEntity
import com.mpcs.audit.core.data.db.UnionLineEntity
import com.mpcs.audit.core.data.db.ValidationConfirmationEntity
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.bilingual.HeadSearchMatcher
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.ScheduleRowConfig
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.domain.ValidationConfirmation
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.serialization.json.Json

internal val dataJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

fun SocietyEntity.toDomain() = Society(
    id = id,
    code = code,
    nameEn = nameEn,
    nameTa = nameTa,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun Society.toEntity() = SocietyEntity(
    id = id,
    code = BilingualText.normalizeNfc(code).trim(),
    normalizedCode = BilingualText.normalizeNfc(code).trim().uppercase(),
    nameEn = BilingualText.normalizeNfc(nameEn).trim(),
    nameTa = BilingualText.normalizeNfc(nameTa).trim(),
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun AppSettingsEntity.toDomain() = AppSettings(
    appLanguage = AppLanguage.fromTagOrDefault(appLanguageTag),
    reportLanguage = AppLanguage.fromTagOrDefault(reportLanguageTag),
    showTamilNumerals = showTamilNumerals,
    currencyStyle = CurrencyStyle.valueOf(currencyStyle),
    negativeStyle = NegativeStyle.valueOf(negativeStyle),
    hasCompletedLanguageOnboarding = hasCompletedLanguageOnboarding,
    appLockEnabled = appLockEnabled,
    biometricEnabled = biometricEnabled,
    lockTimeoutSeconds = lockTimeoutSeconds,
    hideInRecents = hideInRecents,
    hideInRecentsUserSet = hideInRecentsUserSet,
    defaultAssumptions = dataJson.decodeFromString(AccountingAssumptions.serializer(), defaultAssumptionsJson),
)

fun AppSettings.toEntity(pinHash: String? = null) = AppSettingsEntity(
    id = 1,
    appLanguageTag = appLanguage.tag,
    reportLanguageTag = reportLanguage.tag,
    showTamilNumerals = showTamilNumerals,
    currencyStyle = currencyStyle.name,
    negativeStyle = negativeStyle.name,
    hasCompletedLanguageOnboarding = hasCompletedLanguageOnboarding,
    appLockEnabled = appLockEnabled,
    pinHash = pinHash,
    biometricEnabled = biometricEnabled,
    lockTimeoutSeconds = lockTimeoutSeconds,
    hideInRecents = hideInRecents,
    hideInRecentsUserSet = hideInRecentsUserSet,
    defaultAssumptionsJson = dataJson.encodeToString(AccountingAssumptions.serializer(), defaultAssumptions),
)

fun AuditYearEntity.toDomain() = AuditYear(
    id = id,
    societyId = societyId,
    label = label,
    startDateIso = startDateIso,
    endDateIso = endDateIso,
    status = AuditYearStatus.valueOf(status),
    carriedForwardFromYearId = carriedForwardFromYearId,
    sch6BaseOverride = sch6BaseOverridePaise?.let(::Money),
    assumptions = dataJson.decodeFromString(AccountingAssumptions.serializer(), assumptionsJson),
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun AuditYear.toEntity() = AuditYearEntity(
    id = id,
    societyId = societyId,
    label = label.trim(),
    startDateIso = startDateIso.trim(),
    endDateIso = endDateIso.trim(),
    status = status.name,
    carriedForwardFromYearId = carriedForwardFromYearId,
    sch6BaseOverridePaise = sch6BaseOverride?.paise,
    assumptionsJson = dataJson.encodeToString(AccountingAssumptions.serializer(), assumptions),
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun HeadEntity.toDomain() = Head(
    id = id,
    societyId = societyId,
    systemKey = systemKey,
    conceptGroupId = conceptGroupId,
    nameEn = nameEn,
    nameTa = nameTa,
    schedule = ScheduleId.valueOf(schedule),
    kind = HeadKind.valueOf(kind),
    isSystem = isSystem,
    sortOrder = sortOrder,
    retainedOrPayable = retainedOrPayable?.let(Sch6HeadType::valueOf),
    matchKey = matchKey,
    aliases = dataJson.decodeFromString(aliasesJson),
    translationMissing = translationMissing,
)

fun Head.toEntity(): HeadEntity {
    val cleanEn = BilingualText.normalizeNfc(nameEn).trim()
    val cleanTa = BilingualText.normalizeNfc(nameTa).trim()
    return HeadEntity(
        id = id,
        societyId = societyId,
        systemKey = systemKey,
        conceptGroupId = conceptGroupId,
        nameEn = cleanEn,
        nameTa = cleanTa,
        schedule = schedule.name,
        kind = kind.name,
        isSystem = isSystem,
        sortOrder = sortOrder,
        retainedOrPayable = retainedOrPayable?.name,
        matchKey = HeadSearchMatcher.buildCombinedMatchKey(cleanEn, cleanTa),
        aliasesJson = dataJson.encodeToString(aliases),
        translationMissing = cleanEn.isBlank() || cleanTa.isBlank(),
    )
}

fun ScheduleRowConfigEntity.toDomain() = ScheduleRowConfig(
    yearId = yearId,
    schedule = ScheduleId.valueOf(schedule),
    headId = headId,
    lfNumber = lfNumber,
    displayOrder = displayOrder,
)

fun ScheduleRowConfig.toEntity() = ScheduleRowConfigEntity(
    yearId = yearId,
    schedule = schedule.name,
    headId = headId,
    lfNumber = lfNumber,
    displayOrder = displayOrder,
)

fun OpeningBalanceEntity.toDomain() = OpeningBalance(
    id = id,
    yearId = yearId,
    kind = OpeningKind.valueOf(kind),
    headId = headId,
    amount = Money(amountPaise),
    note = note,
)

fun OpeningBalance.toEntity() = OpeningBalanceEntity(
    id = id,
    yearId = yearId,
    kind = kind.name,
    headId = headId,
    amountPaise = amount.paise,
    note = note,
)

fun PriorYearStatementLineEntity.toDomain() = PriorYearStatementLine(
    id = id,
    yearId = yearId,
    statementType = PriorStatementType.valueOf(statementType),
    headId = headId,
    lineKey = lineKey,
    labelEn = labelEn,
    labelTa = labelTa,
    sortOrder = sortOrder,
    amount = Money(amountPaise),
)

fun PriorYearStatementLine.toEntity() = PriorYearStatementLineEntity(
    id = id,
    yearId = yearId,
    statementType = statementType.name,
    headId = headId,
    lineKey = lineKey,
    labelEn = BilingualText.normalizeNfc(labelEn),
    labelTa = BilingualText.normalizeNfc(labelTa),
    sortOrder = sortOrder,
    amountPaise = amount.paise,
)

fun MilkPurchaseEntity.toDomain() = MilkPurchase(
    id = id,
    yearId = yearId,
    headId = headId,
    targetCreditorHeadId = targetCreditorHeadId,
    litres = Litres(centiLitres),
    amount = Money(amountPaise),
)

fun MilkPurchase.toEntity() = MilkPurchaseEntity(
    id = id,
    yearId = yearId,
    headId = headId,
    targetCreditorHeadId = targetCreditorHeadId,
    centiLitres = litres.centiLitres,
    amountPaise = amount.paise,
)

fun MilkSaleEntity.toDomain() = MilkSale(
    id = id,
    yearId = yearId,
    saleType = MilkSaleType.valueOf(saleType),
    headId = headId,
    customCounterTarget = customCounterTarget?.let(MilkSaleCounterTarget::valueOf),
    customCounterHeadId = customCounterHeadId,
    litres = Litres(centiLitres),
    amount = Money(amountPaise),
    bankHeadId = bankHeadId,
)

fun MilkSale.toEntity() = MilkSaleEntity(
    id = id,
    yearId = yearId,
    saleType = saleType.name,
    headId = headId,
    customCounterTarget = customCounterTarget?.name,
    customCounterHeadId = customCounterHeadId,
    centiLitres = litres.centiLitres,
    amountPaise = amount.paise,
    bankHeadId = bankHeadId,
)

fun DayBookEntryEntity.toDomain() = DayBookEntry(
    id = id,
    yearId = yearId,
    part = DayBookPart.valueOf(part),
    category = DayBookCategory.valueOf(category),
    headId = headId,
    customTargetSchedule = customTargetSchedule?.let(ScheduleId::valueOf),
    customTargetColumn = customTargetColumn?.let(ScheduleColumn::valueOf),
    amount = Money(amountPaise),
    note = note,
)

fun DayBookEntry.toEntity(): DayBookEntryEntity {
    val isOther = category == DayBookCategory.R1_OTHER || category == DayBookCategory.P2_OTHER
    return DayBookEntryEntity(
        id = id,
        yearId = yearId,
        part = part.name,
        category = category.name,
        headId = headId,
        customTargetSchedule = if (isOther) customTargetSchedule?.name else null,
        customTargetColumn = if (isOther) customTargetColumn?.name else null,
        amountPaise = amount.paise,
        note = BilingualText.normalizeNfc(note),
    )
}

fun BankEntryEntity.toDomain() = BankEntry(
    id = id,
    yearId = yearId,
    side = BankSide.valueOf(side),
    category = BankCategory.valueOf(category),
    headId = headId,
    customTargetSchedule = customTargetSchedule?.let(ScheduleId::valueOf),
    customTargetColumn = customTargetColumn?.let(ScheduleColumn::valueOf),
    amount = Money(amountPaise),
    note = note,
    bankHeadId = bankHeadId,
)

fun BankEntry.toEntity(): BankEntryEntity {
    val needsExplicitMapping = category == BankCategory.D_OTHER ||
        category == BankCategory.C_OTHER ||
        category == BankCategory.C_PAYMENT_RETURNED_ERROR
    return BankEntryEntity(
        id = id,
        yearId = yearId,
        side = side.name,
        category = category.name,
        headId = headId,
        customTargetSchedule = if (needsExplicitMapping) customTargetSchedule?.name else null,
        customTargetColumn = if (needsExplicitMapping) customTargetColumn?.name else null,
        amountPaise = amount.paise,
        note = BilingualText.normalizeNfc(note),
        bankHeadId = bankHeadId,
    )
}

fun UnionLineEntity.toDomain() = UnionLine(
    id = id,
    yearId = yearId,
    section = UnionSection.valueOf(section),
    direction = UnionDirection.valueOf(direction),
    category = UnionLineCategory.valueOf(category),
    headId = headId,
    amount = Money(amountPaise),
    splitNumerator = splitNumerator,
    splitDenominator = splitDenominator,
    memberHeadId = memberHeadId,
    societyHeadId = societyHeadId,
    customTargetSchedule = customTargetSchedule?.let(ScheduleId::valueOf),
    customTargetHeadId = customTargetHeadId,
    customTargetColumn = customTargetColumn?.let(ScheduleColumn::valueOf),
)

fun UnionLine.toEntity(): UnionLineEntity {
    val isOtherTarget = category == UnionLineCategory.ADD_OTHER ||
        category == UnionLineCategory.DED_DUES_OTHER ||
        category == UnionLineCategory.DED_TRADE_OTHER ||
        category == UnionLineCategory.DED_PURCHASE_OTHER
    return UnionLineEntity(
        id = id,
        yearId = yearId,
        section = section.name,
        direction = direction.name,
        category = category.name,
        headId = headId,
        amountPaise = amount.paise,
        splitNumerator = if (category == UnionLineCategory.DED_SPLIT_OTHER) splitNumerator else null,
        splitDenominator = if (category == UnionLineCategory.DED_SPLIT_OTHER) splitDenominator else null,
        memberHeadId = if (category == UnionLineCategory.DED_SPLIT_OTHER) memberHeadId else null,
        societyHeadId = if (category == UnionLineCategory.DED_SPLIT_OTHER) societyHeadId else null,
        customTargetSchedule = if (isOtherTarget) customTargetSchedule?.name else null,
        customTargetHeadId = if (isOtherTarget) customTargetHeadId else null,
        customTargetColumn = if (isOtherTarget) customTargetColumn?.name else null,
    )
}

fun ScheduleInputEntity.toDomain() = ScheduleInput(
    id = id,
    yearId = yearId,
    schedule = ScheduleId.valueOf(schedule),
    headId = headId,
    column = ScheduleColumn.valueOf(column),
    amount = Money(amountPaise),
)

fun ScheduleInput.toEntity() = ScheduleInputEntity(
    id = id,
    yearId = yearId,
    schedule = schedule.name,
    headId = headId,
    column = column.name,
    amountPaise = amount.paise,
)

fun Schedule6RowEntity.toDomain() = Schedule6Row(
    id = id,
    yearId = yearId,
    headId = headId,
    mode = Sch6EntryMode.valueOf(mode),
    valueScaled = valueScaled,
    headType = Sch6HeadType.valueOf(headType),
)

fun Schedule6Row.toEntity() = Schedule6RowEntity(
    id = id,
    yearId = yearId,
    headId = headId,
    mode = mode.name,
    valueScaled = valueScaled,
    headType = headType.name,
)

fun StockItemEntity.toDomain() = StockItem(
    id = id,
    yearId = yearId,
    headId = headId,
    nameEn = nameEn,
    nameTa = nameTa,
    quantityScaled = quantityScaled,
    rate = Money(ratePaise),
    value = Money(valuePaise),
    isOverrideValue = isOverrideValue,
    isOpening = isOpening,
)

fun StockItem.toEntity() = StockItemEntity(
    id = id,
    yearId = yearId,
    headId = headId,
    nameEn = BilingualText.normalizeNfc(nameEn),
    nameTa = BilingualText.normalizeNfc(nameTa),
    quantityScaled = quantityScaled,
    ratePaise = rate.paise,
    valuePaise = value.paise,
    isOverrideValue = isOverrideValue,
    isOpening = isOpening,
)

fun FixedDepositEntity.toDomain() = FixedDeposit(
    id = id,
    yearId = yearId,
    headId = headId,
    bankName = bankName,
    fdNumber = fdNumber,
    ob = Money(obPaise),
    placed = Money(placedPaise),
    matured = Money(maturedPaise),
)

fun FixedDeposit.toEntity() = FixedDepositEntity(
    id = id,
    yearId = yearId,
    headId = headId,
    bankName = BilingualText.normalizeNfc(bankName),
    fdNumber = BilingualText.normalizeNfc(fdNumber),
    obPaise = ob.paise,
    placedPaise = placed.paise,
    maturedPaise = matured.paise,
)

fun ManualAdjustmentsEntity.toDomain() = ManualAdjustments(
    yearId = yearId,
    depreciation = Money(depreciationPaise),
    otherProvisions = Money(otherProvisionsPaise),
    otherLiabilities = Money(otherLiabilitiesPaise),
)

fun ManualAdjustments.toEntity() = ManualAdjustmentsEntity(
    yearId = yearId,
    depreciationPaise = depreciation.paise,
    otherProvisionsPaise = otherProvisions.paise,
    otherLiabilitiesPaise = otherLiabilities.paise,
)

fun ValidationConfirmationEntity.toDomain() = ValidationConfirmation(
    id = id,
    yearId = yearId,
    checkId = checkId,
    targetKey = targetKey,
    snapshotSignature = snapshotSignature,
    confirmedAtEpochMs = confirmedAtEpochMs,
)

fun ValidationConfirmation.toEntity() = ValidationConfirmationEntity(
    id = id,
    yearId = yearId,
    checkId = checkId,
    targetKey = targetKey,
    snapshotSignature = snapshotSignature,
    confirmedAtEpochMs = confirmedAtEpochMs,
)

