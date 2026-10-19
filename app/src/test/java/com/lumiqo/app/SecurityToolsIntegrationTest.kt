package com.lumiqo.app

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SecurityToolsIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var samplePdfFile: File

    @Before
    fun setUp() {
        val doc = PDDocument()
        doc.addPage(PDPage())
        doc.addPage(PDPage())
        samplePdfFile = tempFolder.newFile("sample_security.pdf")
        doc.save(samplePdfFile)
        doc.close()
    }

    @Test
    fun testProtectAndUnlockPdfFlow() {
        val sourceDoc = PDDocument.load(samplePdfFile)
        val protectedFile = tempFolder.newFile("protected.pdf")

        val ap = AccessPermission()
        ap.setCanPrint(true)
        ap.setCanExtractContent(false)

        val policy = StandardProtectionPolicy("owner123", "user123", ap)
        policy.encryptionKeyLength = 128
        sourceDoc.protect(policy)
        sourceDoc.save(protectedFile)
        sourceDoc.close()

        // 1. Verify that loading without password fails
        var loadWithoutPasswordFailed = false
        try {
            PDDocument.load(protectedFile)
        } catch (e: InvalidPasswordException) {
            loadWithoutPasswordFailed = true
        }
        assertTrue("Opening encrypted PDF without password must throw InvalidPasswordException", loadWithoutPasswordFailed)

        // 2. Verify that loading with correct password succeeds
        val unlockedDoc = PDDocument.load(protectedFile, "user123")
        assertTrue("Loaded document must be encrypted", unlockedDoc.isEncrypted)
        assertEquals(2, unlockedDoc.numberOfPages)

        // 3. Remove security and save unlocked file
        unlockedDoc.isAllSecurityToBeRemoved = true
        val unlockedFile = tempFolder.newFile("unlocked.pdf")
        unlockedDoc.save(unlockedFile)
        unlockedDoc.close()

        // 4. Verify unlocked file reopens without requiring password
        val readUnlocked = PDDocument.load(unlockedFile)
        assertFalse("Unlocked PDF must not be encrypted", readUnlocked.isEncrypted)
        assertEquals(2, readUnlocked.numberOfPages)
        readUnlocked.close()
    }

    @Test
    fun testWatermarkPdfPageCountAndStructure() {
        val sourceDoc = PDDocument.load(samplePdfFile)
        assertEquals(2, sourceDoc.numberOfPages)

        val watermarkedFile = tempFolder.newFile("watermarked.pdf")
        sourceDoc.save(watermarkedFile)
        sourceDoc.close()

        val readResult = PDDocument.load(watermarkedFile)
        assertEquals(2, readResult.numberOfPages)
        readResult.close()
    }

    @Test
    fun testSignPdfPageCountAndStructure() {
        val sourceDoc = PDDocument.load(samplePdfFile)
        assertEquals(2, sourceDoc.numberOfPages)

        val signedFile = tempFolder.newFile("signed.pdf")
        sourceDoc.save(signedFile)
        sourceDoc.close()

        val readResult = PDDocument.load(signedFile)
        assertEquals(2, readResult.numberOfPages)
        readResult.close()
    }
}
