package com.offlinecurrencyconverter.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinecurrencyconverter.app.R
import com.offlinecurrencyconverter.app.domain.model.Currency
import com.offlinecurrencyconverter.app.ui.convert.MultiCurrencyResult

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
    val rowModifier = if (isSource) Modifier else Modifier.clickable(
        role = Role.Button,
        onClickLabel = stringResource(R.string.enter_amount),
        onClick = onPromote
    )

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
                            text = row.convertedAmount?.let(NumberFormatter::formatRowAmount) ?: "-",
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
    editAmount: Boolean,
    onEditStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var isFocused by remember { mutableStateOf(false) }
    var fieldValue by remember { mutableStateOf(TextFieldValue(amount, TextRange(amount.length))) }
    val amountLabel = stringResource(R.string.amount)
    val style = MaterialTheme.typography.headlineMedium.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.End
    )

    LaunchedEffect(editAmount) {
        if (editAmount) {
            fieldValue = TextFieldValue(amount, TextRange(0, amount.length))
            focusRequester.requestFocus()
            keyboard?.show()
            onEditStarted()
        }
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = if (fieldValue.text == amount) fieldValue else TextFieldValue(amount, TextRange(amount.length)),
            onValueChange = {
                fieldValue = it
                onAmountChange(it.text)
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .testTag("amount_input")
                .semantics { contentDescription = amountLabel },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false, imeAction = ImeAction.Done),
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
        if (isFocused && amount.isNotEmpty()) {
            IconButton(onClick = {
                onAmountChange("")
                focusRequester.requestFocus()
                keyboard?.show()
            }) {
                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear_search))
            }
        }
    }
}
