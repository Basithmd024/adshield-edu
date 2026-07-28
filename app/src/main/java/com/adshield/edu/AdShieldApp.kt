package com.adshield.edu

import android.app.Application
import com.adshield.edu.data.BlockRepository

class AdShieldApp : Application() {

    lateinit var blockRepository: BlockRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        blockRepository = BlockRepository()
    }

    companion object {
        lateinit var instance: AdShieldApp
            private set
    }
}
