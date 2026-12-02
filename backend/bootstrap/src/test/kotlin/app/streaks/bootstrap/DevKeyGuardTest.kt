package app.streaks.bootstrap

import java.nio.file.Path
import java.security.KeyPairGenerator
import java.util.Base64
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DevKeyGuardTest {
    private val devPem = Path.of("dev-keys/publicKey.pem").readText()

    private fun otherPem(): String {
        val key = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().public
        val body = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(key.encoded)
        return "-----BEGIN PUBLIC KEY-----\n$body\n-----END PUBLIC KEY-----\n"
    }

    @Test
    fun `a impressao digital guardada e a da chave publica de dev versionada`() {
        assertEquals(DevKeyGuard.DEV_PUBLIC_KEY_SHA256, DevKeyGuard.fingerprint(devPem))
    }

    @Test
    fun `producao com a chave de dev nao sobe`() {
        assertFailsWith<IllegalStateException> { DevKeyGuard.check(production = true, publicKeyPem = devPem) }
    }

    @Test
    fun `a chave de dev com outra quebra de linha tambem e reconhecida`() {
        assertFailsWith<IllegalStateException> {
            DevKeyGuard.check(production = true, publicKeyPem = devPem.replace("\n", "\r\n") + "\n\n")
        }
    }

    @Test
    fun `producao com chave propria sobe`() {
        DevKeyGuard.check(production = true, publicKeyPem = otherPem())
    }

    @Test
    fun `dev e teste podem usar a chave de dev`() {
        DevKeyGuard.check(production = false, publicKeyPem = devPem)
    }
}
