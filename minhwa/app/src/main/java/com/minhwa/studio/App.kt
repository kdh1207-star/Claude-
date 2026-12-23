package com.minhwa.studio

import android.app.Application
import com.minhwa.studio.data.AppDb
import com.minhwa.studio.data.Photos

class App : Application() {
    val db by lazy { AppDb.open(this) }
    val photos by lazy { Photos(this) }

    override fun onCreate() {
        super.onCreate()
        // 0.1.0에서 저장했을 수 있는 API 키를 지운다. 이제 쓰지 않는다.
        deleteSharedPreferences("settings")
    }
}
