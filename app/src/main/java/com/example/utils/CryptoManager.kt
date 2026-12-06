package com.example.utils

import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.GeneralSecurityException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.security.spec.InvalidKeySpecException
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Núcleo criptográfico isolado do AnoteVocê (Etapa 2A).
 *
 * Responsabilidades:
 * - Derivação de KEK com PBKDF2WithHmacSHA256 (nativo a partir da API 26).
 * - Geração segura de DEK aleatória de 256 bits e salts/nonces via SecureRandom.
 * - Cifragem/decifragem autenticada AES/GCM/NoPadding com AAD determinístico.
 * - Proteção (key wrap) e desproteção da DEK pela KEK derivada da senha.
 *
 * Não possui acesso a banco de dados, sistema de arquivos, logs ou UI.
 */
object CryptoManager {
    private val secureRandom = SecureRandom()
    private val aadDomainHeader = "ANOTEVOCE-AAD-V1".toByteArray(Charsets.UTF_8)

    /**
     * Verifica compatibilidade mínima de plataforma (API 26+) e disponibilidade
     * das primitivas JCA exigidas no provedor atual.
     */
    fun verifyPlatformCompatibility() {
        val sdkInt = runCatching { Build.VERSION.SDK_INT }.getOrDefault(0)
        // Em JVM pura de testes unitários, Build.VERSION.SDK_INT retorna 0;
        // em runtime Android real ou Robolectric deve ser >= 26 (Oreo).
        if (sdkInt in 1 until Build.VERSION_CODES.O) {
            throw CryptoException.CryptoProviderException("Versão Android abaixo do mínimo suportado (API 26).")
        }
        try {
            SecretKeyFactory.getInstance(CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256)
            Cipher.getInstance(CryptoConfig.CIPHER_ALGORITHM_AES_GCM)
        } catch (e: NoSuchAlgorithmException) {
            throw CryptoException.CryptoProviderException()
        } catch (e: GeneralSecurityException) {
            throw CryptoException.CryptoProviderException()
        }
    }

    fun generateSalt(sizeBytes: Int = CryptoConfig.DEFAULT_SALT_SIZE_BYTES): ByteArray {
        if (sizeBytes < CryptoConfig.MIN_SALT_SIZE_BYTES) {
            throw CryptoException.InvalidKdfParametersException("Tamanho de salt abaixo do mínimo seguro.")
        }
        val salt = ByteArray(sizeBytes)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun generateSaltBase64(sizeBytes: Int = CryptoConfig.DEFAULT_SALT_SIZE_BYTES): String {
        val salt = generateSalt(sizeBytes)
        return try {
            encodeBase64(salt)
        } finally {
            wipe(salt)
        }
    }

    fun generateNonce(): ByteArray {
        val nonce = ByteArray(CryptoConfig.GCM_NONCE_SIZE_BYTES)
        secureRandom.nextBytes(nonce)
        return nonce
    }

    /**
     * Gera uma DEK aleatória de 256 bits (32 bytes) via SecureRandom.
     * O chamador deve limpar o array retornado com [wipe] quando não for mais necessário.
     */
    fun generateDek(): ByteArray {
        val dek = ByteArray(CryptoConfig.AES_KEY_SIZE_BYTES)
        secureRandom.nextBytes(dek)
        return dek
    }

    fun createKdfParams(
        iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
        saltBytes: ByteArray = generateSalt(CryptoConfig.DEFAULT_SALT_SIZE_BYTES)
    ): KdfParams {
        val saltCopy = saltBytes.copyOf()
        return try {
            val params = KdfParams(
                kdfAlgorithm = CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256,
                iterations = iterations,
                keyLengthBits = CryptoConfig.AES_KEY_SIZE_BITS,
                saltBase64 = encodeBase64(saltCopy)
            )
            validateKdfParams(params)
            params
        } finally {
            wipe(saltCopy)
        }
    }

    fun validateKdfParams(params: KdfParams) {
        if (params.kdfAlgorithm != CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256) {
            throw CryptoException.InvalidKdfParametersException("Algoritmo KDF não suportado.")
        }
        if (params.iterations < CryptoConfig.MIN_PBKDF2_ITERATIONS ||
            params.iterations > CryptoConfig.MAX_PBKDF2_ITERATIONS
        ) {
            throw CryptoException.InvalidKdfParametersException("Número de iterações fora do intervalo permitido.")
        }
        if (params.keyLengthBits != CryptoConfig.AES_KEY_SIZE_BITS) {
            throw CryptoException.InvalidKdfParametersException("Tamanho de chave derivada inválido.")
        }
        val saltBytes = decodeBase64Strict(params.saltBase64)
        try {
            if (saltBytes.size < CryptoConfig.MIN_SALT_SIZE_BYTES) {
                throw CryptoException.InvalidKdfParametersException("Salt abaixo do tamanho mínimo exigido.")
            }
        } finally {
            wipe(saltBytes)
        }
    }

    fun deriveKek(password: String, params: KdfParams): ByteArray {
        val chars = password.toCharArray()
        return try {
            deriveKek(chars, params)
        } finally {
            wipeChars(chars)
        }
    }

    fun deriveKek(password: CharArray, params: KdfParams): ByteArray {
        verifyPlatformCompatibility()
        if (password.isEmpty()) {
            throw CryptoException.InvalidCryptoInputException("Senha vazia não é permitida.")
        }
        validateKdfParams(params)
        val salt = decodeBase64Strict(params.saltBase64)
        var spec: PBEKeySpec? = null
        return try {
            spec = PBEKeySpec(password, salt, params.iterations, params.keyLengthBits)
            val factory = SecretKeyFactory.getInstance(params.kdfAlgorithm)
            val encoded = factory.generateSecret(spec).encoded
                ?: throw CryptoException.CryptoProviderException()
            if (encoded.size != CryptoConfig.AES_KEY_SIZE_BYTES) {
                wipe(encoded)
                throw CryptoException.CryptoProviderException()
            }
            encoded
        } catch (e: CryptoException) {
            throw e
        } catch (e: InvalidKeySpecException) {
            throw CryptoException.InvalidKdfParametersException()
        } catch (e: NoSuchAlgorithmException) {
            throw CryptoException.CryptoProviderException()
        } catch (e: GeneralSecurityException) {
            throw CryptoException.CryptoProviderException()
        } finally {
            spec?.clearPassword()
            wipe(salt)
        }
    }

    /**
     * Serializa o contexto AAD com framing binário por comprimento (4 bytes big-endian + UTF-8),
     * garantindo determinismo absoluto e impossibilidade de colisão por delimitadores no noteId.
     */
    fun buildAad(context: AadContext): ByteArray {
        validateCryptoVersions(context.cryptoVersion, context.payloadSchemaVersion)
        if (context.noteId.isBlank()) {
            throw CryptoException.InvalidCryptoInputException("Identificador da nota inválido para AAD.")
        }
        if (context.algorithm != CryptoConfig.CIPHER_ALGORITHM_AES_GCM) {
            throw CryptoException.InvalidCryptoInputException("Algoritmo inválido para AAD.")
        }
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.write(aadDomainHeader)
        dos.writeInt(context.cryptoVersion)
        dos.writeInt(context.payloadSchemaVersion)
        writeLengthPrefixedUtf8(dos, context.purpose.wireId)
        writeLengthPrefixedUtf8(dos, context.noteId)
        writeLengthPrefixedUtf8(dos, context.algorithm)
        if (context.kdfId != null) {
            dos.writeBoolean(true)
            writeLengthPrefixedUtf8(dos, context.kdfId)
        } else {
            dos.writeBoolean(false)
        }
        if (context.iterations != null) {
            dos.writeBoolean(true)
            dos.writeInt(context.iterations)
        } else {
            dos.writeBoolean(false)
        }
        dos.flush()
        return baos.toByteArray()
    }

    fun encryptAesGcm(
        key: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray
    ): AesGcmCiphertext {
        verifyPlatformCompatibility()
        validateAesKey(key)
        val nonce = generateNonce()
        return try {
            val cipher = Cipher.getInstance(CryptoConfig.CIPHER_ALGORITHM_AES_GCM)
            val keySpec = SecretKeySpec(key, CryptoConfig.AES_ALGORITHM)
            val gcmSpec = GCMParameterSpec(CryptoConfig.GCM_TAG_SIZE_BITS, nonce)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
            if (aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            val output = cipher.doFinal(plaintext)
            if (output.size < CryptoConfig.GCM_TAG_SIZE_BYTES) {
                throw CryptoException.CryptoProviderException()
            }
            val splitIndex = output.size - CryptoConfig.GCM_TAG_SIZE_BYTES
            val ciphertext = output.copyOfRange(0, splitIndex)
            val tag = output.copyOfRange(splitIndex, output.size)
            try {
                AesGcmCiphertext(
                    algorithm = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
                    nonceBase64 = encodeBase64(nonce),
                    ciphertextBase64 = encodeBase64(ciphertext),
                    authTagBase64 = encodeBase64(tag)
                )
            } finally {
                wipe(output, ciphertext, tag)
            }
        } catch (e: CryptoException) {
            throw e
        } catch (e: GeneralSecurityException) {
            throw CryptoException.CryptoProviderException()
        } finally {
            wipe(nonce)
        }
    }

    fun decryptAesGcm(
        key: ByteArray,
        payload: AesGcmCiphertext,
        aad: ByteArray
    ): ByteArray {
        verifyPlatformCompatibility()
        validateAesKey(key)
        if (payload.algorithm != CryptoConfig.CIPHER_ALGORITHM_AES_GCM) {
            throw CryptoException.InvalidCryptoInputException("Algoritmo de cifragem não suportado.")
        }
        val nonce = decodeBase64Strict(payload.nonceBase64)
        val ciphertext = decodeBase64Strict(payload.ciphertextBase64, allowEmpty = true)
        val tag = decodeBase64Strict(payload.authTagBase64)
        var combined: ByteArray? = null
        return try {
            if (nonce.size != CryptoConfig.GCM_NONCE_SIZE_BYTES) {
                throw CryptoException.InvalidCryptoInputException("Nonce com tamanho inválido.")
            }
            if (tag.size != CryptoConfig.GCM_TAG_SIZE_BYTES) {
                throw CryptoException.InvalidCryptoInputException("Tag de autenticação com tamanho inválido.")
            }
            combined = ByteArray(ciphertext.size + tag.size)
            System.arraycopy(ciphertext, 0, combined, 0, ciphertext.size)
            System.arraycopy(tag, 0, combined, ciphertext.size, tag.size)

            val cipher = Cipher.getInstance(CryptoConfig.CIPHER_ALGORITHM_AES_GCM)
            val keySpec = SecretKeySpec(key, CryptoConfig.AES_ALGORITHM)
            val gcmSpec = GCMParameterSpec(CryptoConfig.GCM_TAG_SIZE_BITS, nonce)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
            if (aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            cipher.doFinal(combined)
        } catch (e: CryptoException) {
            throw e
        } catch (e: AEADBadTagException) {
            throw CryptoException.InvalidPasswordOrCorruptedDataException()
        } catch (e: GeneralSecurityException) {
            throw CryptoException.InvalidPasswordOrCorruptedDataException()
        } finally {
            wipe(nonce, ciphertext, tag, combined)
        }
    }

    fun encryptTextWithDek(
        noteId: String,
        dek: ByteArray,
        plaintext: String,
        cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
        payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
    ): AesGcmCiphertext {
        val plainBytes = plaintext.toByteArray(Charsets.UTF_8)
        val aad = buildAad(
            AadContext(
                noteId = noteId,
                purpose = CryptoPurpose.NOTE_CONTENT,
                cryptoVersion = cryptoVersion,
                payloadSchemaVersion = payloadSchemaVersion
            )
        )
        return try {
            encryptAesGcm(dek, plainBytes, aad)
        } finally {
            wipe(plainBytes, aad)
        }
    }

    fun decryptTextWithDek(
        noteId: String,
        dek: ByteArray,
        ciphertext: AesGcmCiphertext,
        cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
        payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
    ): String {
        val aad = buildAad(
            AadContext(
                noteId = noteId,
                purpose = CryptoPurpose.NOTE_CONTENT,
                cryptoVersion = cryptoVersion,
                payloadSchemaVersion = payloadSchemaVersion
            )
        )
        val plainBytes = try {
            decryptAesGcm(dek, ciphertext, aad)
        } finally {
            wipe(aad)
        }
        return try {
            String(plainBytes, Charsets.UTF_8)
        } finally {
            wipe(plainBytes)
        }
    }

    fun wrapDekWithPassword(
        noteId: String,
        dek: ByteArray,
        password: String,
        iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
        cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
        payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
    ): ProtectedDekEnvelope {
        val chars = password.toCharArray()
        return try {
            wrapDekWithPassword(noteId, dek, chars, iterations, cryptoVersion, payloadSchemaVersion)
        } finally {
            wipeChars(chars)
        }
    }

    fun wrapDekWithPassword(
        noteId: String,
        dek: ByteArray,
        password: CharArray,
        iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
        cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
        payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
    ): ProtectedDekEnvelope {
        validateCryptoVersions(cryptoVersion, payloadSchemaVersion)
        validateAesKey(dek)
        val params = createKdfParams(iterations = iterations)
        val kek = deriveKek(password, params)
        val aad = buildAad(
            AadContext(
                noteId = noteId,
                purpose = CryptoPurpose.DEK_WRAP,
                cryptoVersion = cryptoVersion,
                payloadSchemaVersion = payloadSchemaVersion,
                algorithm = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
                kdfId = params.kdfAlgorithm,
                iterations = params.iterations
            )
        )
        return try {
            val wrapped = encryptAesGcm(kek, dek, aad)
            ProtectedDekEnvelope(
                cryptoVersion = cryptoVersion,
                payloadSchemaVersion = payloadSchemaVersion,
                cipherAlgorithm = wrapped.algorithm,
                kdfParams = params,
                dekNonceBase64 = wrapped.nonceBase64,
                wrappedDekBase64 = wrapped.ciphertextBase64,
                dekAuthTagBase64 = wrapped.authTagBase64
            )
        } finally {
            wipe(kek, aad)
        }
    }

    fun unwrapDekWithPassword(
        noteId: String,
        envelope: ProtectedDekEnvelope,
        password: String
    ): ByteArray {
        val chars = password.toCharArray()
        return try {
            unwrapDekWithPassword(noteId, envelope, chars)
        } finally {
            wipeChars(chars)
        }
    }

    fun unwrapDekWithPassword(
        noteId: String,
        envelope: ProtectedDekEnvelope,
        password: CharArray
    ): ByteArray {
        validateCryptoVersions(envelope.cryptoVersion, envelope.payloadSchemaVersion)
        validateKdfParams(envelope.kdfParams)
        val kek = deriveKek(password, envelope.kdfParams)
        val aad = buildAad(
            AadContext(
                noteId = noteId,
                purpose = CryptoPurpose.DEK_WRAP,
                cryptoVersion = envelope.cryptoVersion,
                payloadSchemaVersion = envelope.payloadSchemaVersion,
                algorithm = envelope.cipherAlgorithm,
                kdfId = envelope.kdfParams.kdfAlgorithm,
                iterations = envelope.kdfParams.iterations
            )
        )
        return try {
            val dekBytes = decryptAesGcm(
                key = kek,
                payload = AesGcmCiphertext(
                    algorithm = envelope.cipherAlgorithm,
                    nonceBase64 = envelope.dekNonceBase64,
                    ciphertextBase64 = envelope.wrappedDekBase64,
                    authTagBase64 = envelope.dekAuthTagBase64
                ),
                aad = aad
            )
            if (dekBytes.size != CryptoConfig.AES_KEY_SIZE_BYTES) {
                wipe(dekBytes)
                throw CryptoException.InvalidPasswordOrCorruptedDataException()
            }
            dekBytes
        } finally {
            wipe(kek, aad)
        }
    }

    /**
     * Cifra uma nota completa gerando uma DEK exclusiva, cifrando o conteúdo com a DEK
     * e protegendo a DEK com a KEK derivada da senha.
     */
    fun encryptNoteWithPassword(
        noteId: String,
        plaintext: String,
        password: String,
        iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedNoteEnvelope {
        val chars = password.toCharArray()
        return try {
            encryptNoteWithPassword(noteId, plaintext, chars, iterations)
        } finally {
            wipeChars(chars)
        }
    }

    fun encryptNoteWithPassword(
        noteId: String,
        plaintext: String,
        password: CharArray,
        iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedNoteEnvelope {
        val dek = generateDek()
        return try {
            val dekEnvelope = wrapDekWithPassword(
                noteId = noteId,
                dek = dek,
                password = password,
                iterations = iterations,
                cryptoVersion = CryptoConfig.CRYPTO_VERSION_V1,
                payloadSchemaVersion = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
            )
            val contentCiphertext = encryptTextWithDek(
                noteId = noteId,
                dek = dek,
                plaintext = plaintext,
                cryptoVersion = CryptoConfig.CRYPTO_VERSION_V1,
                payloadSchemaVersion = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1
            )
            EncryptedNoteEnvelope.fromParts(dekEnvelope, contentCiphertext)
        } finally {
            wipe(dek)
        }
    }

    fun decryptNoteWithPassword(
        noteId: String,
        envelope: EncryptedNoteEnvelope,
        password: String
    ): String {
        val chars = password.toCharArray()
        return try {
            decryptNoteWithPassword(noteId, envelope, chars)
        } finally {
            wipeChars(chars)
        }
    }

    fun decryptNoteWithPassword(
        noteId: String,
        envelope: EncryptedNoteEnvelope,
        password: CharArray
    ): String {
        validateCryptoVersions(envelope.cryptoVersion, envelope.payloadSchemaVersion)
        val dek = unwrapDekWithPassword(noteId, envelope.toProtectedDekEnvelope(), password)
        return try {
            decryptTextWithDek(
                noteId = noteId,
                dek = dek,
                ciphertext = envelope.toContentCiphertext(),
                cryptoVersion = envelope.cryptoVersion,
                payloadSchemaVersion = envelope.payloadSchemaVersion
            )
        } finally {
            wipe(dek)
        }
    }

    /**
     * Troca a senha do envelope sem re-criptografar o conteúdo cifrado da nota.
     */
    fun rewrapEnvelopePassword(
        noteId: String,
        envelope: EncryptedNoteEnvelope,
        currentPassword: String,
        newPassword: String,
        newIterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedNoteEnvelope {
        val curChars = currentPassword.toCharArray()
        val newChars = newPassword.toCharArray()
        return try {
            rewrapEnvelopePassword(noteId, envelope, curChars, newChars, newIterations)
        } finally {
            wipeChars(curChars, newChars)
        }
    }

    fun rewrapEnvelopePassword(
        noteId: String,
        envelope: EncryptedNoteEnvelope,
        currentPassword: CharArray,
        newPassword: CharArray,
        newIterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedNoteEnvelope {
        validateCryptoVersions(envelope.cryptoVersion, envelope.payloadSchemaVersion)
        val dek = unwrapDekWithPassword(noteId, envelope.toProtectedDekEnvelope(), currentPassword)
        return try {
            val nextDekEnvelope = wrapDekWithPassword(
                noteId = noteId,
                dek = dek,
                password = newPassword,
                iterations = newIterations,
                cryptoVersion = envelope.cryptoVersion,
                payloadSchemaVersion = envelope.payloadSchemaVersion
            )
            EncryptedNoteEnvelope.fromParts(nextDekEnvelope, envelope.toContentCiphertext())
        } finally {
            wipe(dek)
        }
    }

    fun wipe(vararg arrays: ByteArray?) {
        for (arr in arrays) {
            arr?.fill(0)
        }
    }

    fun wipeChars(vararg arrays: CharArray?) {
        for (arr in arrays) {
            arr?.fill('\u0000')
        }
    }

    private fun validateCryptoVersions(cryptoVersion: Int, payloadSchemaVersion: Int) {
        if (cryptoVersion != CryptoConfig.CRYPTO_VERSION_V1) {
            throw CryptoException.UnsupportedCryptoVersionException()
        }
        if (payloadSchemaVersion != CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1) {
            throw CryptoException.UnsupportedCryptoVersionException("Versão de esquema do payload não suportada.")
        }
    }

    private fun validateAesKey(key: ByteArray) {
        if (key.size != CryptoConfig.AES_KEY_SIZE_BYTES) {
            throw CryptoException.InvalidCryptoInputException("Chave AES deve possuir exatamente 256 bits (32 bytes).")
        }
    }

    private fun writeLengthPrefixedUtf8(dos: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }

    private fun encodeBase64(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)

    private fun decodeBase64Strict(encoded: String, allowEmpty: Boolean = false): ByteArray {
        if (encoded.isEmpty()) {
            if (allowEmpty) return ByteArray(0)
            throw CryptoException.InvalidCryptoInputException("Entrada Base64 vazia.")
        }
        if (encoded.isBlank()) {
            throw CryptoException.InvalidCryptoInputException("Entrada Base64 vazia.")
        }
        return try {
            Base64.getDecoder().decode(encoded)
        } catch (_: IllegalArgumentException) {
            throw CryptoException.InvalidCryptoInputException("Entrada Base64 malformada.")
        }
    }
}
