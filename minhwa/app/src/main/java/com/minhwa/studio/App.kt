package com.minhwa.studio

import android.app.Application
import com.minhwa.studio.data.AppDb
import com.minhwa.studio.data.FormReader
import com.minhwa.studio.data.Photos
import com.minhwa.studio.data.Settings

class App : Application() {
    val db by lazy { AppDb.open(this) }
    val photos by lazy { Photos(this) }
    val settings by lazy { Settings(this) }
    var formReader = FormReader()
}
