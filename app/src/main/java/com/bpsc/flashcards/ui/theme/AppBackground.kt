package com.bpsc.flashcards.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.bpsc.flashcards.R

/**
 * The shared page background image, used everywhere the app paints a full-screen
 * background (and recorded into glass `backdrop`s). One artwork across every
 * screen; switching theme doesn't change it.
 */
@Composable
fun appBackgroundPainter(): Painter = painterResource(R.drawable.app_background)
