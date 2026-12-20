package org.snapbill.app

import android.app.Application
import org.snapbill.app.data.BillService
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.service.PaymentNotificationNotifier

class SecondsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BillService.init(this)
        ModelConfigStore.init(this)
        SmartBookkeepingSettings.init(this)
        if (PendingBillService.deleteExpired(30) > 0) {
            PaymentNotificationNotifier.updateSummary(this)
        }
    }
}
