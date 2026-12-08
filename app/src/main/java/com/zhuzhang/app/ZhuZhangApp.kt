package com.zhuzhang.app

import android.app.Application
import com.zhuzhang.app.data.local.ZhuZhangDatabase
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.data.repository.ZhuZhangRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ZhuZhangApp : Application() {
    lateinit var repository: ZhuZhangRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val db = ZhuZhangDatabase.getInstance(this)
        val attachmentManager = AttachmentManager(this)
        repository = ZhuZhangRepository(db, attachmentManager)
        appScope.launch {
            attachmentManager.cleanupOldTempFiles()
        }
    }
}
