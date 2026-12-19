package org.snapbill.app

import android.app.Application
import org.snapbill.app.data.BillService
import org.snapbill.app.data.ModelConfigStore

class SecondsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BillService.init(this)
        ModelConfigStore.init(this)
    }
}
