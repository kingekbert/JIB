package com.example.ui.screens.pattern_learner

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.SmsPatternEntity
import com.example.ui.theme.ExpenseColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsPatternLearnerScreen(
    viewModel: SmsPatternLearnerViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    var selectedTab by rememberSaveable { mutableStateOf(PatternLearnerTab.CREATE) }
    var currentStep by rememberSaveable {
        mutableStateOf(
            when {
                state.editingPatternId != null || state.extractedFields.isNotEmpty() -> PatternWizardStep.TAGGING
                state.selectedAccountId != null -> PatternWizardStep.SMS_TEXT
                else -> PatternWizardStep.ACCOUNT
            }
        )
    }
    var hasAutoJumpedForInitialLoad by rememberSaveable { mutableStateOf(false) }

    var patternToDelete by remember { mutableStateOf<SmsPatternEntity?>(null) }
    var selectedTokenIndexForSheet by remember { mutableStateOf<Int?>(null) }

    // If opened with an async initialPatternId that finishes loading right after composition,
    // jump cleanly into Step 3 (Tagging) in Edit mode.
    LaunchedEffect(state.editingPatternId, state.extractedFields.isNotEmpty()) {
        if (!hasAutoJumpedForInitialLoad && state.editingPatternId != null && state.extractedFields.isNotEmpty()) {
            selectedTab = PatternLearnerTab.CREATE
            currentStep = PatternWizardStep.TAGGING
            hasAutoJumpedForInitialLoad = true
        }
    }

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            onNavigateBack()
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Intercept system back button inside multi-step wizard so user steps back cleanly before exiting
    BackHandler(enabled = selectedTab == PatternLearnerTab.CREATE && currentStep != PatternWizardStep.ACCOUNT) {
        currentStep = when (currentStep) {
            PatternWizardStep.TAGGING -> PatternWizardStep.SMS_TEXT
            PatternWizardStep.SMS_TEXT -> PatternWizardStep.ACCOUNT
            PatternWizardStep.ACCOUNT -> PatternWizardStep.ACCOUNT
        }
    }

    selectedTokenIndexForSheet?.let { idx ->
        val field = state.extractedFields.getOrNull(idx)
        if (field != null) {
            TokenRolePickerSheet(
                field = field,
                onRoleSelected = { role ->
                    viewModel.updateFieldType(idx, role)
                },
                onDismiss = { selectedTokenIndexForSheet = null }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("یادگیری الگوی پیامک", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PatternLearnerTopTabs(
                selectedTab = selectedTab,
                savedPatternsCount = state.existingPatterns.size,
                isEditingPattern = state.editingPatternId != null,
                onSelectTab = { tab -> selectedTab = tab }
            )

            when (selectedTab) {
                PatternLearnerTab.CREATE -> {
                    PatternWizardStepper(
                        currentStep = currentStep,
                        canNavigateToStep = { target ->
                            when (target) {
                                PatternWizardStep.ACCOUNT -> true
                                PatternWizardStep.SMS_TEXT -> true
                                PatternWizardStep.TAGGING -> state.extractedFields.isNotEmpty()
                            }
                        },
                        onStepClick = { target -> currentStep = target }
                    )

                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(150))
                        },
                        label = "pattern_wizard_step_transition",
                        modifier = Modifier.weight(1f)
                    ) { step ->
                        when (step) {
                            PatternWizardStep.ACCOUNT -> {
                                Step1AccountSelectionContent(
                                    state = state,
                                    onSelectAccount = { accId -> viewModel.selectAccount(accId) },
                                    onClearAccountSelection = { viewModel.clearAccountSelection() },
                                    onSetBankName = { viewModel.setBankName(it) },
                                    onSetAccountIdentifier = { viewModel.setAccountIdentifier(it) },
                                    onContinueToSmsStep = { currentStep = PatternWizardStep.SMS_TEXT }
                                )
                            }

                            PatternWizardStep.SMS_TEXT -> {
                                Step2SmsInputContent(
                                    state = state,
                                    onSampleSmsChange = { viewModel.setSampleSms(it) },
                                    onPasteAndAnalyze = {
                                        val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                        if (clip.isNotBlank()) {
                                            viewModel.setSampleSms(clip)
                                            viewModel.analyzeSms()
                                            currentStep = PatternWizardStep.TAGGING
                                        } else {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("کلیپ‌بورد خالی است")
                                            }
                                        }
                                    },
                                    onAnalyzeAndContinue = {
                                        if (state.sampleSms.isNotBlank()) {
                                            viewModel.analyzeSms()
                                            currentStep = PatternWizardStep.TAGGING
                                        } else {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("لطفاً ابتدا متن پیامک نمونه را وارد کنید.")
                                            }
                                        }
                                    },
                                    onBackToAccountStep = { currentStep = PatternWizardStep.ACCOUNT }
                                )
                            }

                            PatternWizardStep.TAGGING -> {
                                Step3TaggingReviewContent(
                                    state = state,
                                    onSelectBrushRole = { role -> viewModel.setActiveBrushRole(role) },
                                    onTokenTap = { index ->
                                        val brush = state.activeBrushRole
                                        if (brush != null) {
                                            viewModel.updateFieldType(index, brush)
                                        } else {
                                            selectedTokenIndexForSheet = index
                                        }
                                    },
                                    onReanalyze = { viewModel.analyzeSms() },
                                    onBackToSmsStep = { currentStep = PatternWizardStep.SMS_TEXT },
                                    onCancelEdit = {
                                        viewModel.cancelEdit()
                                        currentStep = PatternWizardStep.ACCOUNT
                                        if (state.existingPatterns.isNotEmpty()) {
                                            selectedTab = PatternLearnerTab.SAVED
                                        }
                                    },
                                    onSavePattern = { viewModel.savePattern() }
                                )
                            }
                        }
                    }
                }

                PatternLearnerTab.SAVED -> {
                    SavedPatternsTabContent(
                        state = state,
                        onSearchQueryChange = { viewModel.setPatternSearchQuery(it) },
                        onClearFilters = { viewModel.clearPatternSearchAndFilters() },
                        onToggleOnlySelectedAccount = { viewModel.setFilterOnlySelectedAccount(it) },
                        onSelectBankFilter = { viewModel.setBankFilter(it) },
                        onEditPattern = { pattern ->
                            viewModel.editPattern(pattern)
                            selectedTab = PatternLearnerTab.CREATE
                            currentStep = PatternWizardStep.TAGGING
                        },
                        onRequestDeletePattern = { pattern -> patternToDelete = pattern },
                        onCreateNewPattern = {
                            viewModel.cancelEdit()
                            selectedTab = PatternLearnerTab.CREATE
                            currentStep = PatternWizardStep.ACCOUNT
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    patternToDelete?.let { pattern ->
        val patternTitle = pattern.bankName?.takeIf { it.isNotBlank() } ?: "بانک نامشخص"
        AlertDialog(
            onDismissRequest = { patternToDelete = null },
            title = { Text("حذف الگوی پیامک", fontWeight = FontWeight.Bold) },
            text = {
                Text("آیا از حذف الگوی پیامک «$patternTitle» مطمئن هستید؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deletedPattern = pattern
                        viewModel.deletePattern(deletedPattern.id)
                        patternToDelete = null
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "الگوی «$patternTitle» حذف شد",
                                actionLabel = "بازگردانی",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restorePattern(deletedPattern)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseColor)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { patternToDelete = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}
