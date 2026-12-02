package app.streaks.bootstrap

import io.quarkus.runtime.LaunchMode
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.event.Observes
import jakarta.inject.Singleton
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.Optional
import org.eclipse.microprofile.config.inject.ConfigProperty

/**
 * A chave privada de dev está no git: quem a tem assina um token aceito por qualquer servidor que confie na
 * pública de dev. Em produção o app se recusa a subir com ela, em vez de depender de alguém lembrar de trocar.
 */
object DevKeyGuard {
    /** SHA-256 da chave pública de `dev-keys/publicKey.pem` (DER). O teste confere que continua batendo. */
    const val DEV_PUBLIC_KEY_SHA256 = "342f9fb0b8362a33b5eff04d1becbc0bf715051756e8571c26b1e9bbbe7fa81a"

    /** Impressão digital do conteúdo da chave, sem depender de cabeçalho, quebra de linha ou espaços do PEM. */
    fun fingerprint(pem: String): String {
        val body = pem.lineSequence().filterNot { it.startsWith("-----") }.joinToString("").filterNot { it.isWhitespace() }
        val der = Base64.getDecoder().decode(body)
        return MessageDigest.getInstance("SHA-256").digest(der).joinToString("") { "%02x".format(it) }
    }

    fun check(production: Boolean, publicKeyPem: String) {
        check(!production || fingerprint(publicKeyPem) != DEV_PUBLIC_KEY_SHA256) {
            "A chave JWT configurada é a de desenvolvimento (versionada no git). Use as chaves do Secret streaks-jwt."
        }
    }
}

@Singleton
class DevKeyStartup(
    @param:ConfigProperty(name = "mp.jwt.verify.publickey.location") private val location: Optional<String>,
) {
    fun onStart(@Observes event: StartupEvent) {
        val pem = location.orElse("").takeIf { it.isNotBlank() }?.let(::read) ?: return
        DevKeyGuard.check(LaunchMode.current() == LaunchMode.NORMAL, pem)
    }

    /** Arquivo (como no k8s) ou recurso do classpath; o que não existir fica para o próprio JWT reclamar. */
    private fun read(location: String): String? {
        val file = Path.of(location.removePrefix("file:"))
        if (Files.isReadable(file)) return Files.readString(file)
        return Thread.currentThread().contextClassLoader.getResourceAsStream(location.removePrefix("classpath:"))
            ?.use { String(it.readAllBytes()) }
    }
}
