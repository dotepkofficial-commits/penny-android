package com.penny.app

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.penny.app.data.local.PennyDatabase
import com.penny.app.data.local.PennyMigrations
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PennyDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        PennyDatabase::class.java
    )

    @Test
    fun migrate1To2CreatesReferenceIdIndex() {
        helper.createDatabase("penny_migration_test", 1).apply { close() }
        helper.runMigrationsAndValidate(
            "penny_migration_test",
            2,
            true,
            PennyMigrations.MIGRATION_1_2
        )
    }
}
