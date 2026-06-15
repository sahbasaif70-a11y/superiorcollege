package com.a143.superiorcollege

import android.app.Application
import com.google.firebase.FirebaseApp

class SuperiorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }}