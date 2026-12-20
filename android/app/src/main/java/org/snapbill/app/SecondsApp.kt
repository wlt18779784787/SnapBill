package org.snapbill.app

import android.app.Application
import org.snapbill.app.data.BillService
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings

class SecondsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BillService.init(this)
        ModelConfigStore.init(this)
        SmartBookkeepingSettings.init(this)
        PendingBillService.deleteExpired(30)
    }
}
