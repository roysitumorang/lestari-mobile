package id.lestari.mobile.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun dateTime(at: Instant): String =
    DateTimeFormatter.ofPattern("d MMM, HH:mm", LocalConfiguration.current.locales[0]).format(at.atZone(ZoneId.systemDefault()))

@Composable
fun time(at: Instant): String = DateTimeFormatter.ofPattern("HH:mm").format(at.atZone(ZoneId.systemDefault()))

@Composable
fun date(day: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]).format(day)
