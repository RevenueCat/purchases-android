package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CheckpointDeliveriesFactoryTest {

    @Test
    fun `custom entitlement computation has no checkpoint delivery history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = DeviceCache(context.getSharedPreferences("cec", Context.MODE_PRIVATE), "project")

        assertThat(createCheckpointDeliveries(context, cache::getCachedAppUserID, DefaultDateProvider())).isNull()
        assertThat(File(context.noBackupFilesDir, "RevenueCat").list().orEmpty()).isEmpty()
        assertThat(javaClass.getResource("/checkpoints/sql/create_events.sql")).isNull()
    }
}
