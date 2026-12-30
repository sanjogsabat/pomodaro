package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme

/**
 * Full-screen pitch-black blocker Activity launched when an app hits its daily time limit
 * or is restricted by an active Focus Block.
 * Forces the user out of the restricted app and sends them to the Home screen on tap or back press.
 */
class AppBlockerActivity : ComponentActivity() {

    private val appNameState = mutableStateOf("")
    private val quoteTextState = mutableStateOf(DEFAULT_LIMIT_QUOTE)
    private val subtitleTextState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySlideUpTransition()
        enableEdgeToEdge()

        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        updateFromIntent(intent)

        setContent {
            MyApplicationTheme(isLightMode = false) {
                AppBlockerScreen(
                    appName = appNameState.value,
                    quoteText = quoteTextState.value,
                    subtitleText = subtitleTextState.value,
                    onExitToHome = { navigateToHomeAndFinish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateFromIntent(intent)
        applySlideUpTransition()
    }

    private fun updateFromIntent(intent: Intent?) {
        appNameState.value = intent?.getStringExtra(EXTRA_APP_NAME).orEmpty()
        quoteTextState.value = intent?.getStringExtra(EXTRA_QUOTE_TEXT)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_LIMIT_QUOTE
        subtitleTextState.value = intent?.getStringExtra(EXTRA_SUBTITLE_TEXT)
    }

    private fun applySlideUpTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                R.anim.slide_in_bottom,
                android.R.anim.fade_out
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.slide_in_bottom, android.R.anim.fade_out)
        }
    }

    private fun navigateToHomeAndFinish() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(homeIntent)
        } catch (_: Exception) {}
        finish()
    }

    companion object {
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_QUOTE_TEXT = "extra_quote_text"
        const val EXTRA_SUBTITLE_TEXT = "extra_subtitle_text"
        const val DEFAULT_LIMIT_QUOTE = "\"You've wasted enough time!\""
    }
}

@Composable
fun AppBlockerScreen(
    appName: String,
    onExitToHome: () -> Unit,
    modifier: Modifier = Modifier,
    quoteText: String = AppBlockerActivity.DEFAULT_LIMIT_QUOTE,
    subtitleText: String? = null
) {
    BackHandler(enabled = true) {
        onExitToHome()
    }

    val resolvedSubtitle = subtitleText?.takeIf { it.isNotBlank() }
        ?: if (appName.isNotBlank()) "$appName • Daily limit reached" else ""

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExitToHome
            )
            .testTag("app_blocker_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp)
        ) {
            Text(
                text = quoteText,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                fontSize = 28.sp,
                color = AppTheme.primaryText,
                textAlign = TextAlign.Center,
                lineHeight = 34.sp,
                modifier = Modifier
                    .graphicsLayer(scaleX = 0.95f, scaleY = 1.18f)
                    .testTag("app_blocker_quote_text")
            )

            if (resolvedSubtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = resolvedSubtitle,
                    color = AppTheme.secondaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = FontFamily.SansSerif,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("app_blocker_subtitle")
                )
            }
        }
    }
}
