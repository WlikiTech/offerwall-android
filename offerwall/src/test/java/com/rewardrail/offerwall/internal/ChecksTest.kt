package com.rewardrail.offerwall.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ChecksTest {
    private val pixel = BuildInfo("google/panther/panther:14/UQ1A.240205.004/11269751:user/release-keys", "Pixel 7", "Google", "google", "panther", "panther", "panther", "release-keys")

    @Test fun a_real_phone_is_not_an_emulator() {
        assertFalse(Checks.isEmulator(pixel))
        assertFalse(Checks.isEmulator(BuildInfo("Xiaomi/sweet_in/sweet:13/TKQ1/V14:user/release-keys", "M2101K6P", "Xiaomi", "Redmi", "sweet", "sweet_in", "qcom", "release-keys")))
    }

    @Test fun the_android_studio_emulator_and_genymotion_are() {
        assertTrue(Checks.isEmulator(BuildInfo("google/sdk_gphone64_x86_64/emu64xa:14/UE1A/1:userdebug/dev-keys", "sdk_gphone64_x86_64", "Google", "google", "emu64xa", "sdk_gphone64_x86_64", "ranchu", "dev-keys")))
        assertTrue(Checks.isEmulator(BuildInfo("generic/vbox86p/vbox86p:8.0/OPR6/1:userdebug/test-keys", "Custom Phone", "Genymotion", "generic", "vbox86p", "vbox86p", "vbox86", "test-keys")))
        assertTrue(Checks.isEmulator(pixel.copy(hardware = "goldfish")))
    }

    @Test fun root_is_test_keys_or_an_su_binary() {
        assertFalse(Checks.isRooted("release-keys") { false })
        assertTrue(Checks.isRooted("test-keys") { false })
        assertTrue(Checks.isRooted("release-keys") { it == "/system/xbin/su" })
        assertFalse(Checks.isRooted(null) { throw SecurityException("no access") })   // a refused check is not root
    }

    @Test fun a_second_copy_of_the_app_is_seen() {
        assertFalse(Checks.isCloned("/data/user/0/com.game.coins", "com.game.coins"))
        assertFalse(Checks.isCloned("/data/data/com.game.coins/", "com.game.coins"))
        assertTrue(Checks.isCloned("/data/user/999/com.game.coins", "com.game.coins"))   // MIUI "Dual apps"
        assertTrue(Checks.isCloned("/data/user/0/com.lbe.parallel.intl/parallel/0/com.game.coins_x", "com.game.coins"))   // a cloner's container
    }

    @Test fun screen_and_locale_match_the_server_formats() {
        assertEquals("1080x2400@2.625", Checks.screen(1080, 2400, 2.625f))
        assertEquals("720x1280@2", Checks.screen(720, 1280, 2.0f))
        assertEquals("en-IN", Checks.locale(Locale("en", "IN")))
        assertEquals("hi", Checks.locale(Locale("hi")))
    }

    @Test fun the_request_hash_is_the_servers() {
        // php: hash('sha256', 'pk_test|user-7|1764500000')
        assertEquals("f975d8db3011a3cf774842ae6036d03ffea3af89adb623f39b8ed2767b305e16", Checks.requestHash("pk_test", "user-7", 1764500000))
    }

    @Test fun only_a_real_advertising_id_is_used() {
        assertNull(Checks.usableAdId(null))
        assertNull(Checks.usableAdId("00000000-0000-0000-0000-000000000000"))   // the user opted out
        assertEquals("38400000-8cf0-11bd-b23e-10b96e40000d", Checks.usableAdId("38400000-8CF0-11BD-B23E-10B96E40000D"))
    }
}
