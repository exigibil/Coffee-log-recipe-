package com.example.data.repository

import android.util.Base64
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object CoffeeCryptoAndShareHelper {

    private const val SYNC_V2_PREFIX = "v2:"
    private const val SYNC_SALT_BYTES = 16
    private const val SYNC_IV_BYTES = 12
    private const val SYNC_PBKDF2_ITERATIONS = 120_000

    fun buildShareText(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null): String {
        val lines = mutableListOf<String>()
        lines.add("☕ ${coffee.coffee.name.ifEmpty { "Untitled coffee" }}")
        lines.add("Roaster: ${coffee.coffee.roaster}")
        if (coffee.coffee.origin.isNotBlank()) lines.add("Origin: ${coffee.coffee.origin}")
        val processVariety = listOf(coffee.coffee.process, coffee.coffee.variety).filter { it.isNotBlank() }
        if (processVariety.isNotEmpty()) {
            lines.add(processVariety.joinToString("  ·  Variety: "))
        }

        if (recipe != null) {
            lines.add("———")
            lines.add(buildRecipeBlock(recipe))
        } else {
            coffee.recipes.forEachIndexed { i, r ->
                lines.add("———")
                if (coffee.recipes.size > 1) lines.add("Recipe ${i + 1}:")
                lines.add(buildRecipeBlock(r))
            }
        }

        if (coffee.coffee.notes.isNotBlank()) {
            lines.add("———")
            lines.add("Notes: ${coffee.coffee.notes}")
        }
        return lines.joinToString("\n")
    }

    private fun buildRecipeBlock(recipe: RecipeEntity): String {
        val lines = mutableListOf<String>()
        if (recipe.isBrewRecipe()) {
            lines.add("Brew Method: ${recipe.brewMethod.ifBlank { "Filter Brew" }}")
            if (recipe.grinder.isNotBlank()) {
                val grinderLabel = if (recipe.grinderType == "Upgrade") {
                    if (recipe.grinderUpgrade.isNotBlank()) "${recipe.grinder} (Upgrade: ${recipe.grinderUpgrade})"
                    else "${recipe.grinder} (Upgraded)"
                } else {
                    "${recipe.grinder} (Original)"
                }
                lines.add("Grinder: $grinderLabel")
            }
            val doseStr = recipe.dose.ifEmpty { "?" }
            val targetStr = recipe.targetWaterMl.ifEmpty { "?" }
            val yieldStr = recipe.yieldMl.ifEmpty { targetStr }
            val timeStr = if (recipe.time.isNotBlank()) " (${recipe.time})" else ""
            lines.add("Dose: ${doseStr}g · Target Water: ${targetStr}ml → Yield: ${yieldStr}ml$timeStr")
            val stages = BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
            if (stages.isNotEmpty()) {
                val isSnap = recipe.brewMethod.equals("Snap", ignoreCase = true)
                lines.add("Pour-overs:")
                stages.forEachIndexed { idx, st ->
                    val snapPart = if (isSnap && (st.snaps ?: 0) > 0) " · Snap ${st.snaps}" else ""
                    lines.add("  #${st.stepNumber} ${st.label}: ${st.waterMl.ifBlank { "0" }}ml · ${st.timeSec}s$snapPart")
                    if (idx < stages.lastIndex && st.waitSec > 0) {
                        lines.add("    ↳ Wait ${st.waitSec}s before ${stages[idx + 1].label}")
                    }
                }
            }
            if (recipe.waterPpm.isNotBlank()) lines.add("Water: ${recipe.waterPpm.trim()} ppm")
            if (recipe.notes.isNotBlank()) lines.add("Personal Memo: ${recipe.notes}")
        } else {
            val grinderLabel = if (recipe.grinderType == "Upgrade") {
                if (recipe.grinderUpgrade.isNotBlank()) "${recipe.grinder} (Upgrade: ${recipe.grinderUpgrade})"
                else "${recipe.grinder} (Upgraded)"
            } else {
                "${recipe.grinder} (Original)"
            }
            lines.add("Grinder: $grinderLabel")
            if (recipe.machine.isNotBlank()) lines.add("Machine: ${recipe.machine}")
            if (recipe.dose.isNotBlank() || recipe.yieldMl.isNotBlank()) {
                val doseStr = recipe.dose.ifEmpty { "?" }
                val yieldStr = recipe.yieldMl.ifEmpty { "?" }
                val timeStr = if (recipe.time.isNotBlank()) " (${recipe.time}s)" else ""
                lines.add("Dose: ${doseStr}g → Yield: ${yieldStr}ml$timeStr")
            }
            if (recipe.grindSetting.isNotBlank()) lines.add("Grind: ${recipe.grindSetting}")
            val espressoStages = EspressoExtractionCodec.decodeStages(recipe.pourStagesJson)
            if (espressoStages.isNotEmpty()) {
                lines.addAll(EspressoExtractionCodec.formatShareLines(espressoStages))
            }
            if (recipe.roast.isNotBlank()) lines.add("Roast: ${recipe.roast}")
            if (recipe.waterPpm.isNotBlank()) lines.add("Water: ${recipe.waterPpm.trim()} ppm")
            if (recipe.notes.isNotBlank()) lines.add("Personal Memo: ${recipe.notes}")
        }
        return lines.joinToString("\n")
    }

    suspend fun generateEncryptedSyncPayload(
        passphrase: String,
        coffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>
    ): String = withContext(Dispatchers.Default) {
        val json = CoffeeImportExportHelper.exportToJSON(coffees, roasters)
        val salt = ByteArray(SYNC_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val key = derivePbkdf2Key(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(salt.size + iv.size + encrypted.size)
        System.arraycopy(salt, 0, combined, 0, salt.size)
        System.arraycopy(iv, 0, combined, salt.size, iv.size)
        System.arraycopy(encrypted, 0, combined, salt.size + iv.size, encrypted.size)
        SYNC_V2_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    suspend fun decryptSyncPayloadToJson(
        encryptedBase64: String,
        passphrase: String
    ): String = withContext(Dispatchers.Default) {
        val trimmed = encryptedBase64.trim()
        val (key, iv, cipherText) = if (trimmed.startsWith(SYNC_V2_PREFIX)) {
            val combined = Base64.decode(trimmed.removePrefix(SYNC_V2_PREFIX), Base64.DEFAULT)
            require(combined.size > SYNC_SALT_BYTES + SYNC_IV_BYTES) { "Invalid encrypted sync payload" }
            val salt = combined.copyOfRange(0, SYNC_SALT_BYTES)
            val parsedIv = combined.copyOfRange(SYNC_SALT_BYTES, SYNC_SALT_BYTES + SYNC_IV_BYTES)
            val body = combined.copyOfRange(SYNC_SALT_BYTES + SYNC_IV_BYTES, combined.size)
            Triple(derivePbkdf2Key(passphrase, salt), parsedIv, body)
        } else {
            val combined = Base64.decode(trimmed, Base64.DEFAULT)
            require(combined.size > SYNC_IV_BYTES) { "Invalid encrypted sync payload" }
            val parsedIv = combined.copyOfRange(0, SYNC_IV_BYTES)
            val body = combined.copyOfRange(SYNC_IV_BYTES, combined.size)
            Triple(deriveLegacySha256Key(passphrase), parsedIv, body)
        }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val decrypted = cipher.doFinal(cipherText)
        String(decrypted, Charsets.UTF_8)
    }

    private fun derivePbkdf2Key(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, SYNC_PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun deriveLegacySha256Key(passphrase: String): SecretKeySpec {
        val md = MessageDigest.getInstance("SHA-256")
        val keyBytes = md.digest(passphrase.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }
}
