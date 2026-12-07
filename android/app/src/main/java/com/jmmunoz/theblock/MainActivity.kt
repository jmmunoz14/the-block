package com.jmmunoz.theblock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import com.jmmunoz.theblock.core.ui.LocalClock
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var clock: Clock

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                TheBlockTheme {
                    TheBlockNavHost()
                }
            }
        }
    }
}
