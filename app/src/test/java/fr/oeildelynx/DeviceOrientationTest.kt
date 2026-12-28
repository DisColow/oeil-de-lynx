package fr.oeildelynx

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceOrientationTest {
    @Test fun clearPositionsMapToSurfaceRotations() {
        assertEquals(0, DeviceOrientation.surfaceRotation(5, 0))
        // Téléphone tourné vers la gauche (haut à gauche) : angle capteur 270° → ROTATION_90.
        assertEquals(1, DeviceOrientation.surfaceRotation(270, 0))
        assertEquals(3, DeviceOrientation.surfaceRotation(90, 0))
        assertEquals(2, DeviceOrientation.surfaceRotation(180, 0))
    }

    @Test fun diagonalKeepsCurrentRotation() {
        assertEquals(0, DeviceOrientation.surfaceRotation(60, 0))
        assertEquals(3, DeviceOrientation.surfaceRotation(30, 3))
        assertEquals(3, DeviceOrientation.surfaceRotation(80, 0).let { DeviceOrientation.surfaceRotation(70, it) })
    }

    @Test fun flatPhoneKeepsCurrentRotation() {
        assertEquals(1, DeviceOrientation.surfaceRotation(DeviceOrientation.UNKNOWN, 1))
    }
}

class MuLawTest {
    @Test fun roundTripStaysClose() {
        for (sample in listOf(0, 1, -1, 100, -100, 1000, -1000, 8000, -8000, 32000, -32000, 32767, -32768)) {
            val decoded = MuLaw.decode(MuLaw.encode(sample)).toInt()
            // Erreur de quantification µ-law : relative (~3 %) pour les forts niveaux, quelques unités près de zéro.
            val tolerance = maxOf(8, kotlin.math.abs(sample) / 16)
            org.junit.Assert.assertTrue("$sample → $decoded", kotlin.math.abs(decoded - sample.coerceIn(-32635, 32635)) <= tolerance)
        }
    }

    @Test fun silenceEncodesToStandardByte() {
        assertEquals(0xff.toByte(), MuLaw.encode(0))
        assertEquals(0, MuLaw.decode(0xff.toByte()).toInt())
    }
}

class AlarmSirenTest {
    @Test fun toneIsLoudAndHasExpectedLength() {
        val samples = AlarmSiren.tone(44_100, 960.0, 0.25)
        assertEquals(11_025, samples.size)
        // Sinus écrêté : la plupart des échantillons sont au niveau maximal (son perçant).
        val loud = samples.count { kotlin.math.abs(it.toInt()) >= 32000 }
        org.junit.Assert.assertTrue(loud > samples.size / 2)
    }
}

class MeteringZoneTest {
    @Test fun touchedPointMapsBackToSourceImage() {
        // Coin haut-gauche de la source : après un quart de tour horaire, il est en haut à droite de l’écran.
        assertEquals(0f to 0f, MeteringZone.toSource(1f, 0f, 90))
        assertEquals(0f to 0f, MeteringZone.toSource(1f, 1f, 180))
        assertEquals(0f to 0f, MeteringZone.toSource(0f, 1f, 270))
        assertEquals(0.25f to 0.75f, MeteringZone.toSource(0.25f, 0.75f, 0))
        assertEquals(0.5f to 0.5f, MeteringZone.toSource(0.5f, 0.5f, 450 - 360))
    }
}

class DeterrentSoundsTest {
    @Test fun everySoundIsLoudAndLastsAboutASecond() {
        for (effect in DeterrentSounds.Effect.entries - DeterrentSounds.Effect.CAT_NIGHTMARE) {
            val pcm = DeterrentSounds.render(effect)
            val seconds = pcm.size.toDouble() / DeterrentSounds.RATE
            org.junit.Assert.assertTrue("${effect.id} : ${seconds}s", seconds in 0.4..3.0)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            org.junit.Assert.assertTrue("${effect.id} : crête $peak", peak >= 30_000)
            val rms = kotlin.math.sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size)
            // Son puissant : énergie moyenne élevée (saturation douce), sauf impulsions brèves séparées de silences.
            org.junit.Assert.assertTrue("${effect.id} : RMS $rms", rms > 3_000)
        }
    }

    @Test fun catNightmareIsLongAndAsLoudAsPossible() {
        val pcm = DeterrentSounds.render(DeterrentSounds.Effect.CAT_NIGHTMARE)
        assertEquals((DeterrentSounds.NIGHTMARE_SECONDS * DeterrentSounds.RATE).toInt(), pcm.size)
        val rms = kotlin.math.sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size)
        // Forme d’onde quasi carrée : énergie moyenne très proche de la crête.
        org.junit.Assert.assertTrue("RMS $rms", rms > 18_000)
        org.junit.Assert.assertTrue(pcm.maxOf { kotlin.math.abs(it.toInt()) } >= 32_000)
        // Écoute hors téléphone : LYNX_DUMP_WAV=<chemin> écrit le son en WAV.
        System.getenv("LYNX_DUMP_WAV")?.let { path ->
            val data = java.nio.ByteBuffer.allocate(44 + pcm.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            data.put("RIFF".toByteArray()).putInt(36 + pcm.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                .putInt(DeterrentSounds.RATE).putInt(DeterrentSounds.RATE * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size * 2)
            pcm.forEach { data.putShort(it) }
            java.io.File(path).writeBytes(data.array())
        }
    }

    @Test fun repeatedSoundsAreSequencedNotOverlapped() {
        // Trois coups séparés de silences : la durée doit être la somme, pas celle d’un seul coup.
        val knock = DeterrentSounds.render(DeterrentSounds.Effect.KNOCK)
        assertEquals(((0.16 + 0.16) * 3 * DeterrentSounds.RATE).toInt(), knock.size)
    }
}
