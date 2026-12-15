package ru.slyshumuzyku.app

import android.app.Application
import ru.slyshumuzyku.app.data.PracticeDatabase
import ru.slyshumuzyku.app.data.Settings

class SlyshuApp : Application() {
    val database by lazy { PracticeDatabase.get(this) }
    val settings by lazy { Settings(this) }
}
