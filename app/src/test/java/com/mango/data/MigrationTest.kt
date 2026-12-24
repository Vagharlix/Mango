package com.mango.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Updates a database written by Mango 1.2 (its real schema): food stays in place, climbing is set aside for Klimb. */
@RunWith(AndroidJUnit4::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun mango12(fill: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath("mango.db").apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            javaClass.getResource("/schema-v10.sql")!!.readText().lines().filter { it.isNotBlank() }.forEach(db::execSQL)
            fill(db)
            db.version = 10
        }
    }

    @Test fun foodStaysAndClimbingIsSetAside() = runBlocking {
        mango12 { db ->
            db.execSQL(
                """INSERT INTO user_profile VALUES (1, 31, 178.0, 66.5, 'MALE', 'MODERATE', 15.0, 20.0, 3, 'BOULDERING', '["olives"]', 'EVERGREEN', 12, 20700, 0,
                '["FINGERBOARD","BOULDER_WALL"]', 2, '[]', '[7]', '[]', '["pork"]', '{}', 0, 'ALWAYS', 1.6, '["AIR_FRYER"]', 0,
                4, '["BOULDER"]', '6C', '6A+', '7a', '6c', '["SLAB"]', 20710, 6, '[{"name":"Rouge","color":4294595154,"fromFont":"6B+"}]', 'Rouge', '')""",
            )
            db.execSQL("""INSERT INTO benchmarks VALUES (1, 20701, 66.0, '{"FINGER":12.0,"PULL":25.5}')""")
        }
        val db = MangoDatabase.create(context)
        val p = db.profileDao().get()!!
        assertEquals(UserProfile(age = 31, heightCm = 178.0, weightKg = 66.5, groceryDay = 3, dislikedIngredients = listOf("olives"), breakfastPicks = listOf(7),
            proteinOff = listOf("pork"), wholeChicken = WholeChickenMode.ALWAYS, kitchen = listOf(KitchenTool.AIR_FRYER)), p)
        val export = Json.parseToJsonElement(db.climbingExportDao().get()!!.json).jsonObject
        val climbing = export.getValue("profile").jsonObject
        assertEquals("3", export.getValue("format").jsonPrimitive.content)
        assertEquals("4", climbing.getValue("climbingDays").jsonPrimitive.content)
        assertEquals("66.5", climbing.getValue("weightKg").jsonPrimitive.content)
        assertEquals("SLAB", climbing.getValue("weakPoints").jsonArray.single().jsonPrimitive.content)
        assertEquals("Rouge", climbing.getValue("gymScale").jsonArray.single().jsonObject.getValue("name").jsonPrimitive.content)
        assertEquals("25.5", export.getValue("benchmarks").jsonArray.single().jsonObject.getValue("results").jsonObject.getValue("PULL").jsonPrimitive.content)
        db.close()
    }

    @Test fun anAppWithoutAProfileHasNothingToExport() = runBlocking {
        mango12 {}
        val db = MangoDatabase.create(context)
        assertNull(db.profileDao().get())
        assertNull(db.climbingExportDao().get())
        db.close()
    }
}
