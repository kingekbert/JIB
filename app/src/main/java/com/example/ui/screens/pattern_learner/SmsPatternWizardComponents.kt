package com.example.ui.screens.pattern_learner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.FieldType
import com.example.ui.components.AppSurfaceCard
import com.example.ui.components.subtleCardBorder
import com.example.util.toPersianDigits

internal enum class PatternLearnerTab {
    CREATE,
    SAVED
}

internal enum class PatternWizardStep(val stepNumber: Int, val shortTitle: String) {
    ACCOUNT(1, "حساب"),
    SMS_TEXT(2, "متن پیامک"),
    TAGGING(3, "برچسب‌ها")
}

@Composable
internal fun PatternLearnerTopTabs(
    selectedTab: PatternLearnerTab,
    savedPatternsCount: Int,
    isEditingPattern: Boolean,
    onSelectTab: (PatternLearnerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = subtleCardBorder(0.6f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PatternTabButton(
                title = if (isEditingPattern) "ویرایش الگو" else "ساخت الگو",
                selected = selectedTab == PatternLearnerTab.CREATE,
                onClick = { onSelectTab(PatternLearnerTab.CREATE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("pattern_tab_create")
            )
            PatternTabButton(
                title = if (savedPatternsCount > 0) {
                    "الگوهای ذخیره‌شده (${savedPatternsCount.toPersianDigits()})"
                } else {
                    "الگوهای ذخیره‌شده"
                },
                selected = selectedTab == PatternLearnerTab.SAVED,
                onClick = { onSelectTab(PatternLearnerTab.SAVED) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("pattern_tab_saved")
            )
        }
    }
}

@Composable
private fun PatternTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier.height(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun PatternWizardStepper(
    currentStep: PatternWizardStep,
    canNavigateToStep: (PatternWizardStep) -> Boolean,
    onStepClick: (PatternWizardStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = PatternWizardStep.entries
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, step ->
            val isActive = step == currentStep
            val isCompleted = step.stepNumber < currentStep.stepNumber
            val clickable = canNavigateToStep(step)

            val circleBg = when {
                isActive -> MaterialTheme.colorScheme.primary
                isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val circleContent = when {
                isActive -> MaterialTheme.colorScheme.onPrimary
                isCompleted -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = clickable) { onStepClick(step) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("pattern_step_indicator_${step.stepNumber}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(circleBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "تکمیل‌شده",
                            tint = circleContent,
                            modifier = Modifier.size(15.dp)
                        )
                    } else {
                        Text(
                            text = step.stepNumber.toPersianDigits(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = circleContent
                        )
                    }
                }
                Text(
                    text = step.shortTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive || isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            if (index < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(
                            if (step.stepNumber < currentStep.stepNumber) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            }
                        )
                )
            }
        }
    }
}

@Composable
internal fun Step1AccountSelectionContent(
    state: SmsPatternLearnerUiState,
    onSelectAccount: (Long) -> Unit,
    onClearAccountSelection: () -> Unit,
    onSetBankName: (String) -> Unit,
    onSetAccountIdentifier: (String) -> Unit,
    onContinueToSmsStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAdvancedMeta by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "step1_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "گام ۱ از ۳: انتخاب حساب بانکی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "حسابی که این پیامک به آن مربوط است را انتخاب کنید تا تراکنش‌ها به‌طور دقیق به همین حساب متصل شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "generic_account_option") {
                val isGenericSelected = state.selectedAccountId == null
                SelectableAccountOptionCard(
                    title = "عمومی (بدون محدودیت به یک حساب خاص)",
                    subtitle = "مناسب زمانی که می‌خواهید الگو برای هر حساب این بانک عمل کند",
                    isSelected = isGenericSelected,
                    isGeneric = true,
                    onClick = onClearAccountSelection,
                    modifier = Modifier.testTag("pattern_account_generic")
                )
            }

            items(state.accounts, key = { it.id }) { account ->
                val isSelected = state.selectedAccountId == account.id
                val accountSubtitle = buildString {
                    account.cardNumber?.takeIf { it.isNotBlank() }?.let {
                        append("کارت: ${it.takeLast(4).toPersianDigits()}")
                    }
                    account.shabaNumber?.takeIf { it.isNotBlank() }?.let {
                        if (isNotEmpty()) append(" • ")
                        append("شبا: ${it.takeLast(6).toPersianDigits()}")
                    }
                    if (isEmpty()) append("حساب بانکی ثبت‌شده")
                }
                SelectableAccountOptionCard(
                    title = account.name,
                    subtitle = accountSubtitle,
                    isSelected = isSelected,
                    isGeneric = false,
                    onClick = { onSelectAccount(account.id) },
                    modifier = Modifier.testTag("pattern_account_item_${account.id}")
                )
            }

            item(key = "advanced_meta") {
                AppSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdvancedMeta = !showAdvancedMeta },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تنظیم دستی نام بانک و شناسه (اختیاری)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val summary = buildString {
                                    if (state.bankName.isNotBlank()) append(state.bankName)
                                    if (state.accountIdentifier.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(state.accountIdentifier.takeLast(6))
                                    }
                                }
                                if (summary.isNotBlank()) {
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showAdvancedMeta) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showAdvancedMeta) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = state.bankName,
                                    onValueChange = onSetBankName,
                                    label = { Text("نام بانک") },
                                    placeholder = { Text("مثلاً تجارت، ملت، سامان") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = state.accountIdentifier,
                                    onValueChange = onSetAccountIdentifier,
                                    label = { Text("شناسه حساب یا شماره کارت") },
                                    placeholder = { Text("مثلاً ۴ رقم آخر کارت یا شماره حساب") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        WizardBottomActionBar {
            Button(
                onClick = onContinueToSmsStep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pattern_step1_next_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("ادامه: ورود متن پیامک", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectableAccountOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    isGeneric: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            subtleCardBorder()
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGeneric) Icons.Default.Public else Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "انتخاب‌شده",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun Step2SmsInputContent(
    state: SmsPatternLearnerUiState,
    onSampleSmsChange: (String) -> Unit,
    onPasteAndAnalyze: () -> Unit,
    onAnalyzeAndContinue: () -> Unit,
    onBackToAccountStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "step2_context_pill") {
                ContextSummaryBanner(
                    label = "حساب انتخاب‌شده",
                    value = state.selectedAccount?.name ?: state.bankName.ifBlank { "الگوی عمومی" },
                    actionLabel = "تغییر حساب",
                    onAction = onBackToAccountStep
                )
            }

            item(key = "step2_sms_card") {
                AppSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "گام ۲ از ۳: متن یک پیامک بانکی را وارد کنید",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "متن کامل یک پیامک واریز یا برداشت واقعی این بانک را جای‌گذاری کنید تا جیب‌بان اجزای آن را هوشمندانه تشخیص دهد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = onPasteAndAnalyze,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pattern_paste_sms_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = "جای‌گذاری از کلیپ‌بورد",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "جای‌گذاری از کلیپ‌بورد و تشخیص هوشمند",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.sampleSms,
                            onValueChange = onSampleSmsChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .testTag("pattern_sample_sms_input"),
                            placeholder = {
                                Text("متن کامل پیامک بانکی را اینجا بنویسید یا جای‌گذاری کنید...")
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
        }

        WizardBottomActionBar {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBackToAccountStep,
                    modifier = Modifier
                        .weight(0.35f)
                        .height(50.dp)
                        .testTag("pattern_step2_back_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("قبلی", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onAnalyzeAndContinue,
                    enabled = state.sampleSms.isNotBlank(),
                    modifier = Modifier
                        .weight(0.65f)
                        .height(50.dp)
                        .testTag("pattern_analyze_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تشخیص هوشمند و ادامه", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun Step3TaggingReviewContent(
    state: SmsPatternLearnerUiState,
    onSelectBrushRole: (FieldType?) -> Unit,
    onTokenTap: (Int) -> Unit,
    onReanalyze: () -> Unit,
    onBackToSmsStep: () -> Unit,
    onCancelEdit: () -> Unit,
    onSavePattern: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.editingPatternId != null) {
                item(key = "edit_banner") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "در حال ویرایش الگوی ذخیره‌شده",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            TextButton(onClick = onCancelEdit) {
                                Text("انصراف", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            item(key = "step3_context_banner") {
                ContextSummaryBanner(
                    label = "متن پیامک",
                    value = state.sampleSms.replace("\n", " "),
                    actionLabel = "ویرایش متن",
                    onAction = onBackToSmsStep
                )
            }

            item(key = "step3_live_preview") {
                val hasAmountTagged = state.extractedFields.any { it.fieldType == FieldType.AMOUNT }
                LiveParsedPreviewCard(
                    preview = state.previewParsedSms,
                    hasAmountTagged = hasAmountTagged,
                    autoDetectedCount = state.autoDetectedCount
                )
            }

            item(key = "step3_tagging_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "گام ۳ از ۳: بررسی و اصلاح برچسب‌ها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = onReanalyze,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تشخیص مجدد", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    QuickBrushRoleBar(
                        activeRole = state.activeBrushRole,
                        onSelectRole = onSelectBrushRole
                    )

                    InteractiveSmsTokenBubble(
                        fields = state.extractedFields,
                        onTokenTap = onTokenTap
                    )
                }
            }
        }

        WizardBottomActionBar {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = if (state.editingPatternId != null) onCancelEdit else onBackToSmsStep,
                    modifier = Modifier
                        .weight(0.35f)
                        .height(50.dp)
                        .testTag("pattern_step3_back_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (state.editingPatternId != null) "انصراف" else "قبلی",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = onSavePattern,
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .weight(0.65f)
                        .height(50.dp)
                        .testTag("pattern_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.editingPatternId != null) "به‌روزرسانی الگو" else "تأیید و ذخیره الگو",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextSummaryBanner(
    label: String,
    value: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = subtleCardBorder(0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WizardBottomActionBar(
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                content()
            }
        }
    }
}
