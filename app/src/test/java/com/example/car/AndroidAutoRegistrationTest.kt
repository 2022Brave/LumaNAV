package com.example.car

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Catch accidental removal of projection discovery declarations from the merged app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 34])
class AndroidAutoRegistrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    @Suppress("DEPRECATION")
    fun navigationServiceIsDiscoverable() {
        val intent = Intent("androidx.car.app.CarAppService")
            .addCategory("androidx.car.app.category.NAVIGATION")
            .setPackage(context.packageName)
        val services = context.packageManager.queryIntentServices(intent, 0)
        val service = services.singleOrNull {
            it.serviceInfo.name == LumaNavCarAppService::class.java.name
        }
        assertNotNull("Navigation host service must be registered", service)
        assertTrue(service!!.serviceInfo.exported)
        assertTrue(service.serviceInfo.enabled)
    }

    @Test
    @Suppress("DEPRECATION")
    fun projectionDescriptorAndPermissionsArePackaged() {
        val pm = context.packageManager
        val application = pm.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        val metadata = application.metaData
        assertNotNull(metadata)
        val descriptor = metadata!!.getInt("com.google.android.gms.car.application")
        assertTrue("Missing automotive descriptor", descriptor != 0)
        val parser = context.resources.getXml(descriptor)
        var template = false
        try {
            while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG &&
                    parser.name == "uses" && parser.getAttributeValue(null, "name") == "template") {
                    template = true
                }
            }
        } finally {
            parser.close()
        }
        assertTrue("Automotive descriptor must declare template support", template)
        assertEquals(1, metadata.getInt("androidx.car.app.minCarApiLevel"))
        val permissions = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertTrue("androidx.car.app.NAVIGATION_TEMPLATES" in permissions)
        assertTrue("androidx.car.app.ACCESS_SURFACE" in permissions)
    }

    @Test
    @Suppress("DEPRECATION")
    fun projectionUsesExistingAppIdentityAndPrivateLocationForegroundService() {
        assertEquals("com.lumanav.navigation", context.packageName)
        val service = context.packageManager.getServiceInfo(
            ComponentName(context, NavigationForegroundService::class.java), 0)
        assertTrue(service.enabled)
        assertTrue("Location service must remain private", !service.exported)
        assertTrue((service.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) != 0)
    }
}
