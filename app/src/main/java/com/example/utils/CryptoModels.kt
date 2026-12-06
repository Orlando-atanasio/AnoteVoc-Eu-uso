package com.example.utils

/**
 * Parâmetros e constantes centralizadas do núcleo criptográfico do AnoteVocê.
 * Compatível nativamente com Android API 26+ (minSdk = 26).
 */
object CryptoConfig {
    const val CRYPTO_VERSION_V1: Int = 1
    const val PAYLOAD_SCHEMA_VERSION_V1: Int = 1

    const val CIPHER_ALGORITHM_AES_GCM: String = "AES/GCM/NoPadding"
    const val AES_ALGORITHM: String = "AES"
    const val KDF_ALGORITHM_PBKDF2_HMAC_SHA256: String = "PBKDF2WithHmacSHA256"

    const val AES_KEY_SIZE_BITS: Int = 256
    const val AES_KEY_SIZE_BYTES: Int = 32

    const val GCM_NONCE_SIZE_BYTES: Int = 12 // 96 bits (padrão recomendado para AES-GCM)
    const val GCM_TAG_SIZE_BITS: Int = 128 // 128 bits
    const val GCM_TAG_SIZE_BYTES: Int = 16

    const val MIN_SALT_SIZE_BYTES: Int = 16 // 128 bits
    const val DEFAULT_SALT_SIZE_BYTES: Int = 16

    // OWASP Password Storage Cheat Sheet: 600.000 iterações para PBKDF2-HMAC-SHA256 (mínimo aceito: 210.000)
    const val MIN_PBKDF2_ITERATIONS: Int = 210_000
    const val DEFAULT_PBKDF2_ITERATIONS: Int = 600_000
    const val MAX_PBKDF2_ITERATIONS: Int = 5_000_000
}

/**
 * Separação explícita de domínio/finalidade para dados autenticados adicionais (AAD).
 */
enum class CryptoPurpose(val wireId: String) {
    NOTE_CONTENT("note_content"),
    DEK_WRAP("dek_wrap")
}

/**
 * Contexto estruturado e determinístico para cálculo de AAD.
 */
data class AadContext(
    val noteId: String,
    val purpose: CryptoPurpose,
    val cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
    val payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1,
    val algorithm: String = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
    val kdfId: String? = null,
    val iterations: Int? = null
)

/**
 * Parâmetros explicitamente versionados para derivação da KEK via PBKDF2-HMAC-SHA256.
 */
data class KdfParams(
    val kdfAlgorithm: String = CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256,
    val iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
    val keyLengthBits: Int = CryptoConfig.AES_KEY_SIZE_BITS,
    val saltBase64: String
)

/**
 * Resultado autenticado de cifragem AES-256-GCM (serializável para armazenamento/backup futuro).
 */
data class AesGcmCiphertext(
    val algorithm: String = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
    val nonceBase64: String,
    val ciphertextBase64: String,
    val authTagBase64: String
)

/**
 * Envelope versionado da DEK protegida pela KEK derivada da senha.
 */
data class ProtectedDekEnvelope(
    val cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
    val payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1,
    val cipherAlgorithm: String = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
    val kdfParams: KdfParams,
    val dekNonceBase64: String,
    val wrappedDekBase64: String,
    val dekAuthTagBase64: String
)

/**
 * Estrutura versionada completa contendo material criptográfico de conteúdo + envelope da DEK.
 * Projetada para serialização futura sem dependência de constantes globais implícitas.
 */
data class EncryptedNoteEnvelope(
    val cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1,
    val payloadSchemaVersion: Int = CryptoConfig.PAYLOAD_SCHEMA_VERSION_V1,
    val algorithm: String = CryptoConfig.CIPHER_ALGORITHM_AES_GCM,
    val kdfId: String = CryptoConfig.KDF_ALGORITHM_PBKDF2_HMAC_SHA256,
    val iterations: Int = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS,
    val saltBase64: String,
    val nonceBase64: String,
    val ciphertextBase64: String,
    val authTagBase64: String,
    val wrappedDekBase64: String,
    val dekNonceBase64: String,
    val dekAuthTagBase64: String
) {
    fun toProtectedDekEnvelope(): ProtectedDekEnvelope = ProtectedDekEnvelope(
        cryptoVersion = cryptoVersion,
        payloadSchemaVersion = payloadSchemaVersion,
        cipherAlgorithm = algorithm,
        kdfParams = KdfParams(
            kdfAlgorithm = kdfId,
            iterations = iterations,
            keyLengthBits = CryptoConfig.AES_KEY_SIZE_BITS,
            saltBase64 = saltBase64
        ),
        dekNonceBase64 = dekNonceBase64,
        wrappedDekBase64 = wrappedDekBase64,
        dekAuthTagBase64 = dekAuthTagBase64
    )

    fun toContentCiphertext(): AesGcmCiphertext = AesGcmCiphertext(
        algorithm = algorithm,
        nonceBase64 = nonceBase64,
        ciphertextBase64 = ciphertextBase64,
        authTagBase64 = authTagBase64
    )

    companion object {
        fun fromParts(
            dekEnvelope: ProtectedDekEnvelope,
            contentCiphertext: AesGcmCiphertext
        ): EncryptedNoteEnvelope = EncryptedNoteEnvelope(
            cryptoVersion = dekEnvelope.cryptoVersion,
            payloadSchemaVersion = dekEnvelope.payloadSchemaVersion,
            algorithm = contentCiphertext.algorithm,
            kdfId = dekEnvelope.kdfParams.kdfAlgorithm,
            iterations = dekEnvelope.kdfParams.iterations,
            saltBase64 = dekEnvelope.kdfParams.saltBase64,
            nonceBase64 = contentCiphertext.nonceBase64,
            ciphertextBase64 = contentCiphertext.ciphertextBase64,
            authTagBase64 = contentCiphertext.authTagBase64,
            wrappedDekBase64 = dekEnvelope.wrappedDekBase64,
            dekNonceBase64 = dekEnvelope.dekNonceBase64,
            dekAuthTagBase64 = dekEnvelope.dekAuthTagBase64
        )
    }
}

/**
 * Exceções controladas do núcleo criptográfico sem vazamento de dados sensíveis nas mensagens.
 */
sealed class CryptoException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidPasswordOrCorruptedDataException(
        message: String = "Falha de autenticação ao desproteger os dados."
    ) : CryptoException(message, null)

    class UnsupportedCryptoVersionException(
        message: String = "Versão criptográfica não suportada."
    ) : CryptoException(message, null)

    class InvalidKdfParametersException(
        message: String = "Parâmetros de derivação de chave inválidos."
    ) : CryptoException(message, null)

    class InvalidCryptoInputException(
        message: String = "Parâmetros criptográficos inválidos."
    ) : CryptoException(message, null)

    class CryptoProviderException(
        message: String = "Provedor criptográfico indisponível."
    ) : CryptoException(message, null)
}
