package com.freethisapp

import android.app.Application
import com.freethisapp.core.featureapi.FeatureEntry
import com.freethisapp.expenses.ExpensesFeature

class FreeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ExpensesFeature.init(this)
    }

    companion object {
        /** Every vertical in the app. Adding Cardbook or Fitness later is one line here. */
        val features: List<FeatureEntry> = listOf(ExpensesFeature)
    }
}
