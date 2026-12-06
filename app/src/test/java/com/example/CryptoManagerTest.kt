package com.example

import com.example.utils.AadContext
import com.example.utils.AesGcmCiphertext
import com.example.utils.CryptoConfig
import com.example.utils.CryptoException
import com.example.utils.CryptoManager
import com.example.utils.CryptoPurpose
import com.example.utils.EncryptedNoteEnvelope
import com.example.utils.KdfParams
import com.example.utils.ProtectedDekEnvelope
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class CryptoManagerTest {

    // =========================================================================
    // 1. TESTES DE KDF (PBKDF2WithHmacSHA256)
    // =========================================================================

    @Test
    fun `kdf generates different keys for same password with two different salts`() {
        val params1 = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
        val params2 = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)

        assertNotEquals(params1.saltBase64, params2.saltBase64)

        val kek1 = CryptoManager.deriveKek("MinhaSenhaForte#2026", params1)
        val kek2 = CryptoManager.deriveKek("MinhaSenhaForte#2026", params2)
        try {
            assertEquals(CryptoConfig.AES_KEY_SIZE_BYTES, kek1.size)
            assertEquals(CryptoConfig.AES_KEY_SIZE_BYTES, kek2.size)
            assertFalse(kek1.contentEquals(kek2))
        } finally {
            CryptoManager.wipe(kek1, kek2)
        }
    }

    @Test
    fun `kdf generates identical key for same password and same parameters`() {
        val params = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
        val kek1 = CryptoManager.deriveKek("SenhaDeterministica!99", params)
        val kek2 = CryptoManager.deriveKek("SenhaDeterministica!99".toCharArray(), params)
        try {
            assertArrayEquals(kek1, kek2)
        } finally {
            CryptoManager.wipe(kek1, kek2)
        }
    }

    @Test
    fun `kdf rejects invalid parameters, weak iterations, short salt, and empty password`() {
        val validSalt = CryptoManager.generateSaltBase64()

        // Algoritmo inválido
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.validateKdfParams(
                KdfParams(
                    kdfAlgorithm = "PBKDF2WithHmacSHA1",
                    iterations = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
                    keyLengthBits = 256,
                    saltBase64 = validSalt
                )
            )
        }

        // Iterações abaixo do mínimo
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS - 1)
        }

        // Iterações acima do máximo
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.createKdfParams(iterations = CryptoConfig.MAX_PBKDF2_ITERATIONS + 1)
        }

        // Tamanho de chave != 256 bits
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.validateKdfParams(
                KdfParams(
                    kdfAlgorithm = CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256,
                    iterations = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
                    keyLengthBits = 128,
                    saltBase64 = validSalt
                )
            )
        }

        // Salt menor que 16 bytes
        val shortSaltB64 = Base64.getEncoder().encodeToString(ByteArray(15) { 0x11 })
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.validateKdfParams(
                KdfParams(
                    iterations = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
                    saltBase64 = shortSaltB64
                )
            )
        }

        // Senha vazia
        val params = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.deriveKek("", params)
        }
    }

    @Test
    fun `kdf performance benchmark measures derivation times safely`() {
        val paramsMin = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
        val paramsDefault = CryptoManager.createKdfParams(iterations = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS)

        val t0 = System.nanoTime()
        val kekMin = CryptoManager.deriveKek("SenhaTesteBenchmark!2026", paramsMin)
        val elapsedMinMs = (System.nanoTime() - t0) / 1_000_000.0

        val t1 = System.nanoTime()
        val kekDefault = CryptoManager.deriveKek("SenhaTesteBenchmark!2026", paramsDefault)
        val elapsedDefaultMs = (System.nanoTime() - t1) / 1_000_000.0

        try {
            assertEquals(32, kekMin.size)
            assertEquals(32, kekDefault.size)
            assertTrue(elapsedMinMs >= 0.0)
            assertTrue(elapsedDefaultMs >= 0.0)
            println(
                "PBKDF2WithHmacSHA256 benchmark: " +
                    "${CryptoConfig.MIN_PBKDF2_ITERATIONS} it=${"%.2f".format(elapsedMinMs)} ms | " +
                    "${CryptoConfig.DEFAULT_PBKDF2_ITERATIONS} it=${"%.2f".format(elapsedDefaultMs)} ms"
            )
        } finally {
            CryptoManager.wipe(kekMin, kekDefault)
        }
    }

    // =========================================================================
    // 2. TESTES AES-256-GCM
    // =========================================================================

    @Test
    fun `aes gcm encrypts and decrypts plain text and json payload`() {
        val dek = CryptoManager.generateDek()
        try {
            val text = "Anotação confidencial com acentuação: ação, coração, café 🔐"
            val encText = CryptoManager.encryptTextWithDek("note-1", dek, text)
            val decText = CryptoManager.decryptTextWithDek("note-1", dek, encText)
            assertEquals(text, decText)

            val jsonPayload = """{"title":"Banco","body":"Agência 0001","checklist":[{"id":"c1","text":"Token","checked":true}]}"""
            val encJson = CryptoManager.encryptTextWithDek("note-json", dek, jsonPayload)
            val decJson = CryptoManager.decryptTextWithDek("note-json", dek, encJson)
            assertEquals(jsonPayload, decJson)
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    @Test
    fun `aes gcm handles empty, small, and large payloads cleanly`() {
        val dek = CryptoManager.generateDek()
        try {
            val emptyEnc = CryptoManager.encryptTextWithDek("note-empty", dek, "")
            assertEquals("", emptyEnc.ciphertextBase64)
            assertEquals("", CryptoManager.decryptTextWithDek("note-empty", dek, emptyEnc))
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek(
                    "note-empty",
                    dek,
                    emptyEnc.copy(authTagBase64 = flipFirstBitBase64(emptyEnc.authTagBase64))
                )
            }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.decryptTextWithDek(
                    "note-empty",
                    dek,
                    emptyEnc.copy(ciphertextBase64 = "   ")
                )
            }

            val smallEnc = CryptoManager.encryptTextWithDek("note-small", dek, "Oi")
            assertEquals("Oi", CryptoManager.decryptTextWithDek("note-small", dek, smallEnc))

            val largeText = "Linha confidencial de nota longa 0123456789.\n".repeat(12_000) // ~528 KB
            val largeEnc = CryptoManager.encryptTextWithDek("note-large", dek, largeText)
            val largeDec = CryptoManager.decryptTextWithDek("note-large", dek, largeEnc)
            assertEquals(largeText, largeDec)
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    @Test
    fun `aes gcm generates unique nonces across consecutive encryptions`() {
        val dek = CryptoManager.generateDek()
        try {
            val nonces = (1..25).map {
                CryptoManager.encryptTextWithDek("note-nonce", dek, "Mesmo conteúdo").nonceBase64
            }.toSet()
            assertEquals(25, nonces.size)
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    @Test
    fun `aes gcm rejects tampered ciphertext, nonce, tag, and aad without returning partial data`() {
        val dek = CryptoManager.generateDek()
        try {
            val secret = "Segredo completo que não pode vazar parcialmente"
            val enc = CryptoManager.encryptTextWithDek("note-auth", dek, secret)

            // 1. Alterar 1 byte do texto cifrado
            val tamperedCiphertext = enc.copy(ciphertextBase64 = flipFirstBitBase64(enc.ciphertextBase64))
            var returnedOnCipherTamper: String? = null
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                returnedOnCipherTamper = CryptoManager.decryptTextWithDek("note-auth", dek, tamperedCiphertext)
            }
            assertEquals(null, returnedOnCipherTamper)

            // 2. Alterar 1 byte do nonce
            val tamperedNonce = enc.copy(nonceBase64 = flipFirstBitBase64(enc.nonceBase64))
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek("note-auth", dek, tamperedNonce)
            }

            // 3. Alterar 1 byte da tag de autenticação
            val tamperedTag = enc.copy(authTagBase64 = flipFirstBitBase64(enc.authTagBase64))
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek("note-auth", dek, tamperedTag)
            }

            // 4. Alterar AAD (noteId diferente)
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek("note-outro-id", dek, enc)
            }
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    // =========================================================================
    // 3. TESTES DE DEK E ENVELOPE DE CHAVES
    // =========================================================================

    @Test
    fun `dek wrap and unwrap recovers exact key and rejects wrong password or tampered envelope`() {
        val dek = CryptoManager.generateDek()
        val originalCopy = dek.copyOf()
        try {
            assertEquals(CryptoConfig.AES_KEY_SIZE_BYTES, dek.size)
            assertFalse(dek.all { it == 0.toByte() })

            val envelope = CryptoManager.wrapDekWithPassword(
                noteId = "note-dek-1",
                dek = dek,
                password = "SenhaSuperSegura#123",
                iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
            )

            // Recupera DEK idêntica com senha correta
            val recovered = CryptoManager.unwrapDekWithPassword("note-dek-1", envelope, "SenhaSuperSegura#123")
            try {
                assertArrayEquals(originalCopy, recovered)
            } finally {
                CryptoManager.wipe(recovered)
            }

            // Falha com senha incorreta sem diferenciar mensagem de adulteração
            val wrongPassErr = assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword("note-dek-1", envelope, "SenhaErrada#123")
            }

            // Falha após adulteração do envelope (wrappedDek, dekNonce, dekTag, salt, iterations)
            val tamperedWrappedErr = assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-dek-1",
                    envelope.copy(wrappedDekBase64 = flipFirstBitBase64(envelope.wrappedDekBase64)),
                    "SenhaSuperSegura#123"
                )
            }
            assertEquals(wrongPassErr.message, tamperedWrappedErr.message)

            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-dek-1",
                    envelope.copy(dekNonceBase64 = flipFirstBitBase64(envelope.dekNonceBase64)),
                    "SenhaSuperSegura#123"
                )
            }
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-dek-1",
                    envelope.copy(dekAuthTagBase64 = flipFirstBitBase64(envelope.dekAuthTagBase64)),
                    "SenhaSuperSegura#123"
                )
            }
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-dek-1",
                    envelope.copy(kdfParams = envelope.kdfParams.copy(iterations = envelope.kdfParams.iterations + 1)),
                    "SenhaSuperSegura#123"
                )
            }
        } finally {
            CryptoManager.wipe(dek, originalCopy)
        }
    }

    @Test
    fun `password rotation rewraps dek without re-encrypting note ciphertext`() {
        val envelope = CryptoManager.encryptNoteWithPassword(
            noteId = "note-rotate",
            plaintext = "Conteúdo longo protegido",
            password = "SenhaAntiga#1",
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )

        val rewrapped = CryptoManager.rewrapEnvelopePassword(
            noteId = "note-rotate",
            envelope = envelope,
            currentPassword = "SenhaAntiga#1",
            newPassword = "SenhaNova#2",
            newIterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )

        // O conteúdo cifrado permanece intacto (sem re-cifragem do payload)
        assertEquals(envelope.ciphertextBase64, rewrapped.ciphertextBase64)
        assertEquals(envelope.nonceBase64, rewrapped.nonceBase64)
        assertEquals(envelope.authTagBase64, rewrapped.authTagBase64)

        // Nova senha abre, senha antiga falha
        assertEquals(
            "Conteúdo longo protegido",
            CryptoManager.decryptNoteWithPassword("note-rotate", rewrapped, "SenhaNova#2")
        )
        assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
            CryptoManager.decryptNoteWithPassword("note-rotate", rewrapped, "SenhaAntiga#1")
        }
    }

    // =========================================================================
    // 4. TESTES DE ISOLAMENTO, AAD DETERMINÍSTICO, VERSIONAMENTO E SERIALIZAÇÃO
    // =========================================================================

    @Test
    fun `aad framing is deterministic, unambiguous, and isolates noteId and purpose`() {
        val aadContent = CryptoManager.buildAad(AadContext(noteId = "note-a", purpose = CryptoPurpose.NOTE_CONTENT))
        val aadContentRepeat = CryptoManager.buildAad(AadContext(noteId = "note-a", purpose = CryptoPurpose.NOTE_CONTENT))
        val aadOtherNote = CryptoManager.buildAad(AadContext(noteId = "note-b", purpose = CryptoPurpose.NOTE_CONTENT))
        val aadWrap = CryptoManager.buildAad(AadContext(noteId = "note-a", purpose = CryptoPurpose.DEK_WRAP))
        val aadDelimiterInjection = CryptoManager.buildAad(
            AadContext(noteId = "note-a|note_content", purpose = CryptoPurpose.NOTE_CONTENT)
        )

        assertArrayEquals(aadContent, aadContentRepeat)
        assertFalse(aadContent.contentEquals(aadOtherNote))
        assertFalse(aadContent.contentEquals(aadWrap))
        assertFalse(aadContent.contentEquals(aadDelimiterInjection))

        // Transferir envelope para outro noteId deve falhar
        val env = CryptoManager.encryptNoteWithPassword(
            noteId = "note-origem",
            plaintext = "Dados da nota original",
            password = "SenhaNota#1",
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )
        assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
            CryptoManager.decryptNoteWithPassword("note-destino", env, "SenhaNota#1")
        }

        // Uso de AAD de finalidade errada na decifragem AES-GCM deve falhar
        val dek = CryptoManager.generateDek()
        try {
            val cipher = CryptoManager.encryptAesGcm(dek, "texto".toByteArray(), aadContent)
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptAesGcm(dek, cipher, aadWrap)
            }
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    @Test
    fun `unsupported format version and invalid key or nonce sizes are rejected safely`() {
        val env = CryptoManager.encryptNoteWithPassword(
            noteId = "note-ver",
            plaintext = "Versão 1",
            password = "SenhaVersao#1",
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )

        assertThrowsCrypto<CryptoException.UnsupportedCryptoVersionException> {
            CryptoManager.decryptNoteWithPassword("note-ver", env.copy(cryptoVersion = 99), "SenhaVersao#1")
        }
        assertThrowsCrypto<CryptoException.UnsupportedCryptoVersionException> {
            CryptoManager.decryptNoteWithPassword("note-ver", env.copy(payloadSchemaVersion = 2), "SenhaVersao#1")
        }

        // Chave AES de tamanho inválido
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.encryptAesGcm(ByteArray(16), "oi".toByteArray(), "aad".toByteArray())
        }

        // Nonce de tamanho inválido
        val validDek = CryptoManager.generateDek()
        try {
            val badNoncePayload = AesGcmCiphertext(
                nonceBase64 = Base64.getEncoder().encodeToString(ByteArray(8)),
                ciphertextBase64 = Base64.getEncoder().encodeToString(ByteArray(4)),
                authTagBase64 = Base64.getEncoder().encodeToString(ByteArray(16))
            )
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.decryptAesGcm(validDek, badNoncePayload, byteArrayOf())
            }
        } finally {
            CryptoManager.wipe(validDek)
        }
    }

    @Test
    fun `encrypted envelope serializes and deserializes cleanly with gson and errors hide secrets`() {
        val secretText = "ConteudoSuperSecretoXYZ"
        val secretPass = "SenhaUltraSecreta987"
        val envelope = CryptoManager.encryptNoteWithPassword(
            noteId = "note-gson",
            plaintext = secretText,
            password = secretPass,
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )

        val gson = Gson()
        val json = gson.toJson(envelope)
        assertFalse(json.contains(secretText))
        assertFalse(json.contains(secretPass))

        val restored = gson.fromJson(json, EncryptedNoteEnvelope::class.java)
        assertEquals(envelope, restored)
        assertEquals(secretText, CryptoManager.decryptNoteWithPassword("note-gson", restored, secretPass))

        // Mensagem de erro não pode vazar senha nem conteúdo
        val ex = assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
            CryptoManager.decryptNoteWithPassword("note-gson", restored, "TentativaErrada999")
        }
        assertFalse(ex.message.orEmpty().contains("TentativaErrada999"))
        assertFalse(ex.message.orEmpty().contains(secretPass))
        assertFalse(ex.message.orEmpty().contains(secretText))
    }

    @Test
    fun `wipe zeroes sensitive byte and char arrays`() {
        val dek = CryptoManager.generateDek()
        val chars = "SegredoEmChars".toCharArray()
        CryptoManager.wipe(dek)
        CryptoManager.wipeChars(chars)
        assertTrue(dek.all { it == 0.toByte() })
        assertTrue(chars.all { it == '\u0000' })
    }

    // =========================================================================
    // 5. TESTES DA ETAPA 2A.1 — VALIDAÇÃO ESTRITA, UNICODE, ISOLAMENTO E VAZIO
    // =========================================================================

    @Test
    fun `strict json parsing and gson deserialization reject missing, null, empty, malformed, and invalid fields`() {
        val envelope = CryptoManager.encryptNoteWithPassword(
            noteId = "note-json-strict",
            plaintext = "Conteúdo JSON estrito",
            password = "SenhaJson#2026",
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )
        val json = CryptoManager.toJson(envelope)
        val parsed = CryptoManager.parseEncryptedNoteEnvelopeJson(json)
        assertEquals(envelope, parsed)
        assertEquals(
            "Conteúdo JSON estrito",
            CryptoManager.decryptNoteWithPassword("note-json-strict", parsed, "SenhaJson#2026")
        )

        // Round-trip também dos modelos auxiliares
        val dekEnv = envelope.toProtectedDekEnvelope()
        assertEquals(dekEnv, CryptoManager.parseProtectedDekEnvelopeJson(CryptoManager.toJson(dekEnv)))
        val contentCipher = envelope.toContentCiphertext()
        assertEquals(contentCipher, CryptoManager.parseAesGcmCiphertextJson(CryptoManager.toJson(contentCipher)))
        assertEquals(dekEnv.kdfParams, CryptoManager.parseKdfParamsJson(CryptoManager.toJson(dekEnv.kdfParams)))

        // 1. JSON estruturalmente inválido
        for (badJson in listOf("", "   ", "{invalido", "[]", "null", "\"texto\"", "$json extra")) {
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.parseEncryptedNoteEnvelopeJson(badJson)
            }
        }

        // 2. Campo obrigatório ausente e campo explicitamente null (em todos os campos)
        val requiredFields = listOf(
            "cryptoVersion", "payloadSchemaVersion", "algorithm", "kdfId", "iterations",
            "saltBase64", "nonceBase64", "ciphertextBase64", "authTagBase64",
            "wrappedDekBase64", "dekNonceBase64", "dekAuthTagBase64"
        )
        for (field in requiredFields) {
            val missingObj = JsonParser.parseString(json).asJsonObject.apply { remove(field) }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.parseEncryptedNoteEnvelopeJson(missingObj.toString())
            }

            val nullObj = JsonParser.parseString(json).asJsonObject.apply { add(field, null) }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.parseEncryptedNoteEnvelopeJson(nullObj.toString())
            }
        }

        // 3. Mesmo via Gson().fromJson direto (que injeta null em propriedades Kotlin),
        // validateEncryptedNoteEnvelope / decryptNoteWithPassword não lançam NullPointerException.
        val gsonCorruptedEmpty = Gson().fromJson("{}", EncryptedNoteEnvelope::class.java)
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.validateEncryptedNoteEnvelope(gsonCorruptedEmpty)
        }
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.decryptNoteWithPassword("note-json-strict", gsonCorruptedEmpty, "SenhaJson#2026")
        }
        val gsonCorruptedKdf = Gson().fromJson("""{"kdfAlgorithm":"PBKDF2WithHmacSHA256","iterations":210000,"keyLengthBits":256}""", KdfParams::class.java)
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.validateKdfParams(gsonCorruptedKdf)
        }
        val gsonCorruptedDek = Gson().fromJson("""{"cryptoVersion":1,"payloadSchemaVersion":1,"cipherAlgorithm":"AES/GCM/NoPadding"}""", ProtectedDekEnvelope::class.java)
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.validateProtectedDekEnvelope(gsonCorruptedDek)
        }

        // 4. Campo Base64 vazio quando não permitido e Base64 malformado
        for (nonEmptyB64Field in listOf("saltBase64", "nonceBase64", "authTagBase64", "wrappedDekBase64", "dekNonceBase64", "dekAuthTagBase64")) {
            val emptyB64Obj = JsonParser.parseString(json).asJsonObject.apply { addProperty(nonEmptyB64Field, "") }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.parseEncryptedNoteEnvelopeJson(emptyB64Obj.toString())
            }
            val badB64Obj = JsonParser.parseString(json).asJsonObject.apply { addProperty(nonEmptyB64Field, "@@@invalido@@@") }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.parseEncryptedNoteEnvelopeJson(badB64Obj.toString())
            }
        }

        // 5. Parâmetros KDF inválidos e versões não suportadas
        val weakIterObj = JsonParser.parseString(json).asJsonObject.apply { addProperty("iterations", 1_000) }
        assertThrowsCrypto<CryptoException.InvalidKdfParametersException> {
            CryptoManager.parseEncryptedNoteEnvelopeJson(weakIterObj.toString())
        }
        val floatIterObj = JsonParser.parseString(json).asJsonObject.apply { addProperty("iterations", 210000.5) }
        assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
            CryptoManager.parseEncryptedNoteEnvelopeJson(floatIterObj.toString())
        }
        val badVerObj = JsonParser.parseString(json).asJsonObject.apply { addProperty("cryptoVersion", 2) }
        assertThrowsCrypto<CryptoException.UnsupportedCryptoVersionException> {
            CryptoManager.parseEncryptedNoteEnvelopeJson(badVerObj.toString())
        }
        assertThrowsCrypto<CryptoException.UnsupportedCryptoVersionException> {
            envelope.copy(cryptoVersion = 2).toProtectedDekEnvelope()
        }
        assertThrowsCrypto<CryptoException.UnsupportedCryptoVersionException> {
            envelope.copy(payloadSchemaVersion = 9).toProtectedDekEnvelope()
        }
    }

    @Test
    fun `wrap and unwrap reject invalid aad inputs and empty or malformed dek envelopes before kdf`() {
        val dek = CryptoManager.generateDek()
        try {
            // noteId vazio/em branco falha na validação/AAD em wrapDekWithPassword
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.wrapDekWithPassword("", dek, "SenhaValida#1", iterations = CryptoConfig.MAX_PBKDF2_ITERATIONS)
            }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.wrapDekWithPassword("   ", dek, "SenhaValida#1", iterations = CryptoConfig.MAX_PBKDF2_ITERATIONS)
            }

            val validEnvelope = CryptoManager.wrapDekWithPassword(
                noteId = "note-early-val",
                dek = dek,
                password = "SenhaValida#1",
                iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
            )

            // noteId inválido em unwrapDekWithPassword
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword("", validEnvelope, "SenhaValida#1")
            }

            // wrappedDekBase64 vazio deve ser rejeitado antes de derivar KEK (mesmo com MAX_PBKDF2_ITERATIONS)
            val emptyWrappedEnvelope = validEnvelope.copy(
                wrappedDekBase64 = "",
                kdfParams = validEnvelope.kdfParams.copy(iterations = CryptoConfig.MAX_PBKDF2_ITERATIONS)
            )
            val t0 = System.nanoTime()
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword("note-early-val", emptyWrappedEnvelope, "SenhaValida#1")
            }
            val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
            assertTrue("Rejeição estrutural demorou demais ($elapsedMs ms), indicando execução indevida de KDF", elapsedMs < 1_000.0)

            // salt vazio ou malformado e campos Base64 malformados no envelope da DEK
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-early-val",
                    validEnvelope.copy(kdfParams = validEnvelope.kdfParams.copy(saltBase64 = "")),
                    "SenhaValida#1"
                )
            }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-early-val",
                    validEnvelope.copy(kdfParams = validEnvelope.kdfParams.copy(saltBase64 = "!!invalido!!")),
                    "SenhaValida#1"
                )
            }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-early-val",
                    validEnvelope.copy(dekNonceBase64 = "!!invalido!!"),
                    "SenhaValida#1"
                )
            }
            assertThrowsCrypto<CryptoException.InvalidCryptoInputException> {
                CryptoManager.unwrapDekWithPassword(
                    "note-early-val",
                    validEnvelope.copy(dekAuthTagBase64 = "!!invalido!!"),
                    "SenhaValida#1"
                )
            }
        } finally {
            CryptoManager.wipe(dek)
        }
    }

    @Test
    fun `unicode passwords across accents, scripts, emojis, and normalization forms behave consistently`() {
        val unicodePasswords = listOf(
            "CaféComPão#2026",
            "Пароль密码كلمة#1",
            "Chave🔐🗝️Notas",
            "Combinação\u0065\u0301#99"
        )

        for ((index, pass) in unicodePasswords.withIndex()) {
            val params = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
            val kekFromString = CryptoManager.deriveKek(pass, params)
            val kekFromChars = CryptoManager.deriveKek(pass.toCharArray(), params)
            try {
                assertArrayEquals("Divergência String vs CharArray para senha Unicode #$index", kekFromString, kekFromChars)
            } finally {
                CryptoManager.wipe(kekFromString, kekFromChars)
            }

            val env = CryptoManager.encryptNoteWithPassword(
                noteId = "note-unicode-$index",
                plaintext = "Conteúdo protegido com senha Unicode #$index",
                password = pass,
                iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
            )
            assertEquals(
                "Conteúdo protegido com senha Unicode #$index",
                CryptoManager.decryptNoteWithPassword("note-unicode-$index", env, pass.toCharArray())
            )
        }

        // Política documentada: sem normalização Unicode silenciosa entre NFC e NFD.
        val nfcPassword = "caf\u00e9#2026"
        val nfdPassword = "cafe\u0301#2026"
        val sharedParams = CryptoManager.createKdfParams(iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS)
        val kekNfc = CryptoManager.deriveKek(nfcPassword, sharedParams)
        val kekNfd = CryptoManager.deriveKek(nfdPassword, sharedParams)
        try {
            assertFalse(kekNfc.contentEquals(kekNfd))
        } finally {
            CryptoManager.wipe(kekNfc, kekNfd)
        }

        val envNfc = CryptoManager.encryptNoteWithPassword(
            noteId = "note-nfc",
            plaintext = "Segredo NFC",
            password = nfcPassword,
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )
        assertEquals("Segredo NFC", CryptoManager.decryptNoteWithPassword("note-nfc", envNfc, nfcPassword))
        assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
            CryptoManager.decryptNoteWithPassword("note-nfc", envNfc, nfdPassword)
        }
    }

    @Test
    fun `unwrapDekWithPassword isolates noteId directly and empty payload rejects tampered nonce and aad`() {
        val dek = CryptoManager.generateDek()
        try {
            // 1. Chamada direta a unwrapDekWithPassword com noteId diferente deve falhar
            val dekEnvelope = CryptoManager.wrapDekWithPassword(
                noteId = "nota-A",
                dek = dek,
                password = "SenhaIsolamento#1",
                iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
            )
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.unwrapDekWithPassword("nota-B", dekEnvelope, "SenhaIsolamento#1")
            }

            // 2. Payload vazio exige autenticação GCM válida (nonce, tag e AAD)
            val emptyCipher = CryptoManager.encryptTextWithDek("nota-vazia", dek, "")
            assertEquals("", emptyCipher.ciphertextBase64)
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek(
                    "nota-vazia",
                    dek,
                    emptyCipher.copy(nonceBase64 = flipFirstBitBase64(emptyCipher.nonceBase64))
                )
            }
            assertThrowsCrypto<CryptoException.InvalidPasswordOrCorruptedDataException> {
                CryptoManager.decryptTextWithDek("nota-vazia-outro-id", dek, emptyCipher)
            }
        } finally {
            CryptoManager.wipe(dek)
        }

        // 3. Troca de senha preserva exatamente os bytes decodificados do payload cifrado
        val original = CryptoManager.encryptNoteWithPassword(
            noteId = "nota-bytes",
            plaintext = "Texto cujo ciphertext deve permanecer byte-a-byte idêntico",
            password = "Senha1#2026",
            iterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )
        val rotated = CryptoManager.rewrapEnvelopePassword(
            noteId = "nota-bytes",
            envelope = original,
            currentPassword = "Senha1#2026",
            newPassword = "Senha2#2026",
            newIterations = CryptoConfig.MIN_PBKDF2_ITERATIONS
        )
        assertArrayEquals(
            Base64.getDecoder().decode(original.ciphertextBase64),
            Base64.getDecoder().decode(rotated.ciphertextBase64)
        )
        assertArrayEquals(
            Base64.getDecoder().decode(original.nonceBase64),
            Base64.getDecoder().decode(rotated.nonceBase64)
        )
        assertArrayEquals(
            Base64.getDecoder().decode(original.authTagBase64),
            Base64.getDecoder().decode(rotated.authTagBase64)
        )
    }

    private fun flipFirstBitBase64(b64: String): String {
        val bytes = Base64.getDecoder().decode(b64)
        bytes[0] = (bytes[0].toInt() xor 0x01).toByte()
        return Base64.getEncoder().encodeToString(bytes)
    }

    private inline fun <reified T : Throwable> assertThrowsCrypto(block: () -> Unit): T {
        try {
            block()
        } catch (t: Throwable) {
            if (t is T) return t
            fail("Esperava ${T::class.java.simpleName}, mas lançou ${t::class.java.simpleName}: ${t.message}")
        }
        fail("Esperava ${T::class.java.simpleName}, mas nenhuma exceção foi lançada.")
        throw AssertionError()
    }
}
