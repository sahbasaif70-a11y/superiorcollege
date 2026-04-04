package com.a143.superiorcollege

import androidx.annotation.DrawableRes

data class OnboardingPage(
    val title: String,
    val description: String,
    @DrawableRes val foregroundimage: Int,//The illustration in the center
    @DrawableRes val backgroundimage: Int//The background image
)
