package app.streaks.bootstrap

import io.quarkus.test.junit.main.QuarkusMainLauncher
import io.quarkus.test.junit.main.QuarkusMainTest
import io.quarkus.test.junit.QuarkusTestProfile
import io.quarkus.test.junit.TestProfile
import io.quarkus.test.junit.main.Launch
import io.quarkus.test.junit.main.LaunchResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Perfil com as variáveis STREAKS_ADMIN_* que o Job de init recebe em produção.
 *
 * O admin só é semeado num banco SEM usuários, e os outros testes deste módulo inserem usuários.
 * Um nome de banco próprio muda a configuração do Dev Services, que então sobe um Postgres novo
 * (vazio) para este perfil: o teste não depende da ordem de execução das classes.
 */
class InitAdminProfile : QuarkusTestProfile {
    override fun getConfigOverrides() = mapOf(
        "quarkus.datasource.devservices.db-name" to "streaks_init",
        "streaks.admin.email" to "init@streaks.local",
        "streaks.admin.password" to "init-password-123",
    )
}

@QuarkusMainTest
class InitModeTest {
    @Test
    @Launch("init")
    fun `init migra e sai com codigo 0 sem esperar`(result: LaunchResult) {
        assertEquals(0, result.exitCode())
    }
}

@QuarkusMainTest
@TestProfile(InitAdminProfile::class)
class InitModeAdminTest {
    @Test
    fun `init cria o primeiro usuario e sai com codigo 0`(launcher: QuarkusMainLauncher) {
        val result = launcher.launch("init")
        assertEquals(0, result.exitCode())
        assertTrue(result.getOutput().contains("Usuário inicial criado"), result.getOutput())
    }
}
