package io.github.mikk3722.rejser

import androidx.compose.runtime.Composable
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen

class AboutScreen(sealedActivity: SealedLightActivity) : SimpleLightScreen<Unit>(sealedActivity) {
    @Composable
    override fun Content() {
        ToolPage(title = "Om", onBack = { goBack() }) {
            ScrollList {
                Row2("Data fra Transitous", "Kilder: transitous.org/sources")
                Row2("Køreplaner og realtid", "Leveret af Rejsekort & Rejseplan A/S. Toolet er uofficielt.")
                Row2("Kort og adresser", "© OpenStreetMap-bidragydere")
                Row2(
                    "Privatliv",
                    "Dine søgninger sendes til Transitous. Gemte rejser og seneste steder bliver på telefonen.",
                )
            }
        }
    }
}
