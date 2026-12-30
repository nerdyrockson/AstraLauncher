package com.gathin.tvhome

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Config.dir: the primary folder once it exists, so getExternalFilesDir (slow on some USB
 * drives, #4868) is skipped.
 */
public open class ConfigDirTest {
    @JvmField @field:Rule public var tmp: TemporaryFolder = TemporaryFolder()

    @Throws(Exception::class)
    @Test
    public open fun anExistingPrimaryFolderSkipsTheFallback() {
        val primary: File = tmp.newFolder("files")
        assertSame(
            primary,
            Config.dir(
                primary,
                {
                    run {
                        throw AssertionError(
                            "getExternalFilesDir must not run when the folder exists"
                        )
                    }
                },
            ),
        )
    }

    @Test
    public open fun aMissingPrimaryFolderAsksTheFallback() {
        val fallback: File = File(tmp.getRoot(), "fallback")
        assertSame(fallback, Config.dir(File(tmp.getRoot(), "missing"), { fallback }))
    }

    @Throws(Exception::class)
    @Test
    public open fun aFileInPlaceOfTheFolderAsksTheFallback() {
        val notAFolder: File = tmp.newFile("files")
        assertEquals(File("x"), Config.dir(notAFolder, { File("x") }))
    }

    @Test
    public open fun unavailableStorageStaysNull() {
        assertNull(Config.dir(File(tmp.getRoot(), "missing"), { null }))
    }
}
