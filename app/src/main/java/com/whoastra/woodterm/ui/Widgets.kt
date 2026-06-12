package com.whoastra.woodterm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.ui.theme.Wt

private val FieldShape = RoundedCornerShape(5.dp)

@Composable
fun FieldLabel(text: String) {
    Text(text, color = Wt.TEXT_DIM, fontSize = 11.sp)
}

@Composable
fun WtButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> Wt.PANEL
        accent -> Wt.HIGHLIGHT
        else -> Wt.ACCENT
    }
    val fg = if (enabled) Wt.TEXT else Wt.TEXT_DIM
    Box(
        modifier
            .clip(FieldShape)
            .background(bg)
            .border(1.dp, if (accent && enabled) Wt.HIGHLIGHT else Wt.ACCENT, FieldShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/** A checkable button — used for Pause, Repeat, display modes, Start/Stop toggles. */
@Composable
fun WtToggleChip(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> Wt.PANEL
        checked -> Wt.HIGHLIGHT
        else -> Wt.ACCENT
    }
    val fg = if (enabled) Wt.TEXT else Wt.TEXT_DIM
    Box(
        modifier
            .clip(FieldShape)
            .background(bg)
            .border(1.dp, if (checked && enabled) Wt.HIGHLIGHT else Wt.ACCENT, FieldShape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun WtCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier.clickable(enabled = enabled) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = Wt.HIGHLIGHT,
                uncheckedColor = Wt.TEXT_DIM,
                checkmarkColor = Wt.TEXT,
            ),
        )
        Text(label, color = if (enabled) Wt.TEXT else Wt.TEXT_DIM, fontSize = 13.sp)
    }
}

@Composable
fun WtTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    numeric: Boolean = false,
) {
    Column(modifier) {
        if (label != null) {
            FieldLabel(label)
            Spacer(Modifier.size(3.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(FieldShape)
                .background(Wt.BG)
                .border(1.dp, Wt.ACCENT, FieldShape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            if (value.isEmpty() && placeholder != null) {
                Text(placeholder, color = Wt.TEXT_DIM, fontSize = 13.sp, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (enabled) Wt.TEXT else Wt.TEXT_DIM,
                    fontSize = 13.sp,
                ),
                cursorBrush = SolidColor(Wt.HIGHLIGHT),
                keyboardOptions = if (numeric) {
                    KeyboardOptions(keyboardType = KeyboardType.Number)
                } else {
                    KeyboardOptions.Default
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun WtDropdown(
    label: String?,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            FieldLabel(label)
            Spacer(Modifier.size(3.dp))
        }
        Box {
            Row(
                Modifier
                    .clip(FieldShape)
                    .background(Wt.BG)
                    .border(1.dp, Wt.ACCENT, FieldShape)
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selected,
                    color = if (enabled) Wt.TEXT else Wt.TEXT_DIM,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Text("▾", color = Wt.TEXT_DIM, fontSize = 12.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (opt in options) {
                    DropdownMenuItem(
                        text = { Text(opt, color = Wt.TEXT, fontSize = 13.sp) },
                        onClick = {
                            expanded = false
                            onSelect(opt)
                        },
                    )
                }
            }
        }
    }
}

/** Editable text field with a dropdown of suggestions (used for baud rate). */
@Composable
fun WtComboField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    options: List<String>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    numeric: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            FieldLabel(label)
            Spacer(Modifier.size(3.dp))
        }
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(FieldShape)
                    .background(Wt.BG)
                    .border(1.dp, Wt.ACCENT, FieldShape)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = if (enabled) Wt.TEXT else Wt.TEXT_DIM,
                        fontSize = 13.sp,
                    ),
                    cursorBrush = SolidColor(Wt.HIGHLIGHT),
                    keyboardOptions = if (numeric) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions.Default
                    },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "▾",
                    color = Wt.TEXT_DIM,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(enabled = enabled) { expanded = true }
                        .padding(start = 8.dp),
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (opt in options) {
                    DropdownMenuItem(
                        text = { Text(opt, color = Wt.TEXT, fontSize = 13.sp) },
                        onClick = {
                            expanded = false
                            onValueChange(opt)
                        },
                    )
                }
            }
        }
    }
}

/** Collapsible panel card — the phone equivalent of the desktop collapse buttons. */
@Composable
fun ExpandableCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Wt.PANEL)
            .border(1.dp, Wt.ACCENT, RoundedCornerShape(6.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (expanded) "▾" else "▸", color = Wt.TEXT_DIM, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                title,
                color = Wt.TEXT,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (expanded) {
            Column(
                Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                content = content,
            )
        }
    }
}
