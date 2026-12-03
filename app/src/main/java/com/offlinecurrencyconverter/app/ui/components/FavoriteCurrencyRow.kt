package com.offlinecurrencyconverter.app.ui.components

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinecurrencyconverter.app.R
import com.offlinecurrencyconverter.app.domain.model.Currency
import com.offlinecurrencyconverter.app.ui.convert.MultiCurrencyResult
import kotlinx.coroutines.launch

@Composable
internal fun SwipeToRemoveFavorite(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { distance -> distance / 2 } }
    val label = stringResource(R.string.remove_favorite)
    SwipeToDismissBox(
        state = state,
        modifier = modifier.clip(RoundedCornerShape(22.dp)).semantics {
            customActions = listOf(CustomAccessibilityAction(label) {
                onRemove()
                true
            })
        },
        onDismiss = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onRemove()
        },
        backgroundContent = {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    ) {
        content()
    }
}

@Composable
internal fun FavoriteCurrencyRow(
    row: MultiCurrencyResult,
    source: Currency,
    amount: String,
    onAmountChange: (String) -> Unit,
    amountEditor: ConversionAmountEditor,
    onPromote: () -> Unit,
    onOpenPicker: () -> Unit,
    editAmount: Boolean,
    onEditStarted: () -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val currency = row.currency
    val isSource = currency.code == source.code
    val shape = RoundedCornerShape(22.dp)
    val displayedAmount = row.convertedAmount?.let(NumberFormatter::formatRowAmount)
    val copyValue = if (isSource) {
        NumberFormatter.parseConversionAmount(amount)?.let {
            if (amount.any { character -> character in NumberFormatter.AMOUNT_OPERATORS }) {
                NumberFormatter.formatCalculatedAmount(it)
            } else {
                amount
            }
        }
    } else {
        displayedAmount
    }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copyLabel = stringResource(R.string.copy_result)
    val onCopy: (() -> Unit)? = copyValue?.let { value ->
        {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(currency.code, value)))
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(context, R.string.result_copied, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val rowModifier = when {
        !isSource -> Modifier.combinedClickable(
            role = Role.Button,
            onClickLabel = stringResource(R.string.enter_amount),
            onLongClickLabel = copyLabel,
            onLongClick = onCopy,
            onClick = onPromote
        )
        onCopy != null -> Modifier
            .pointerInput(copyValue) { detectTapGestures(onLongPress = { onCopy() }) }
            .semantics {
                onLongClick(label = copyLabel) {
                    onCopy()
                    true
                }
            }
        else -> Modifier
    }

    Surface(
        modifier = modifier.fillMaxWidth().clip(shape).then(rowModifier)
            .testTag(if (isSource) "source_row_${currency.code}" else "currency_row_${currency.code}"),
        shape = shape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (isSource) {
                Text(
                    text = stringResource(R.string.from),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlagDrawables.getFlagResource(currency.code)?.let { flag ->
                    Image(
                        painter = painterResource(flag),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(28.dp).clip(CircleShape)
                    )
                }
                Text(
                    text = currency.code,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onOpenPicker,
                    modifier = Modifier.testTag(
                        if (isSource) "source_currency_button" else "currency_picker_${currency.code}"
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.select_currency)
                    )
                }
                if (isSource) {
                    SourceAmount(
                        amount = amount,
                        onAmountChange = onAmountChange,
                        amountEditor = amountEditor,
                        editAmount = editAmount,
                        onEditStarted = onEditStarted,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = displayedAmount ?: "-",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Medium,
                            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 24.sp, stepSize = 1.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().testTag("multi_result_${currency.code}")
                        )
                        row.rate?.let { rate ->
                            Text(
                                text = "1 ${source.code} → ${NumberFormatter.formatRate(rate)} ${currency.code}",
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceAmount(
    amount: String,
    onAmountChange: (String) -> Unit,
    amountEditor: ConversionAmountEditor,
    editAmount: Boolean,
    onEditStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val amountLabel = stringResource(R.string.amount)
    val style = MaterialTheme.typography.headlineMedium.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.End
    )

    LaunchedEffect(editAmount) {
        if (editAmount) {
            amountEditor.selectAll(amount)
            focusRequester.requestFocus()
            onEditStarted()
        }
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = amountEditor.value(amount),
            onValueChange = { amountEditor.update(it, onAmountChange) },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { amountEditor.isFocused = it.isFocused }
                .testTag("amount_input")
                .semantics { contentDescription = amountLabel },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = CalculatorKeyboardOptions,
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (amount.isEmpty()) {
                        Text(
                            text = amountLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("placeholder_text")
                        )
                    }
                    innerTextField()
                }
            }
        )
        if (amountEditor.isFocused && amount.isNotEmpty()) {
            IconButton(onClick = {
                amountEditor.press("AC", amount, onAmountChange)
                focusRequester.requestFocus()
            }) {
                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear_search))
            }
        }
    }
}
