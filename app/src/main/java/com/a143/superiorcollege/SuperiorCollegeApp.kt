package com.a143.superiorcollege

import android.app.Application
import com.cloudinary.android.MediaManager

class SuperiorCollegeApp : Application() {
    override fun onCreate() {
        super.onCreate()

        // Configure Cloudinary
        val config = mapOf(
            "cloud_name" to "ddyuspk2f",
            "api_key" to "583258431273921",
            "api_secret" to "lLYu0zWPUtI8McKl_XkkKANqtQQ"
        )

        // Initialize MediaManager
        MediaManager.init(this, config)
    }
}