package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

class BrandingSplashScreenTest {

    @Test
    fun bundledSplashLogoResourceMatchesUnalteredTransparentPng() {
        val candidates = listOf(
            File("src/main/res/drawable/munu_editz_transparent.png"),
            File("app/src/main/res/drawable/munu_editz_transparent.png")
        )
        val logoFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected bundled splash drawable PNG to exist", logoFile != null && logoFile.isFile)

        val image = ImageIO.read(logoFile!!)
        assertEquals(1239, image.width)
        assertEquals(1024, image.height)
        assertTrue("Expected PNG alpha channel to be preserved", image.colorModel.hasAlpha())

        val stringsCandidates = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        )
        val stringsFile = stringsCandidates.firstOrNull { it.exists() }
        assertTrue("Expected strings.xml to exist", stringsFile != null && stringsFile.isFile)
        assertTrue(stringsFile!!.readText().contains("splash_logo_description"))
    }
}
