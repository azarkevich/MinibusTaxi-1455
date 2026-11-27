package by.azarkevich.minibustaxi.chertyazh

import android.app.Application

class ChertyazhApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Analytics.init(this)
    }
}
