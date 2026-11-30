package app.streaks.bootstrap

import io.quarkus.runtime.Quarkus
import io.quarkus.runtime.QuarkusApplication
import io.quarkus.runtime.annotations.QuarkusMain

/**
 * Ponto de entrada. Com o argumento `init` (Job de cada release) a inicialização completa já
 * rodou quando `run` é chamado (migrações do Flyway e StartupEvent, que cria o primeiro usuário),
 * então basta sair com 0. Sem argumento, sobe o servidor e espera o encerramento.
 */
@QuarkusMain
class StreaksMain : QuarkusApplication {
    override fun run(vararg args: String): Int {
        if (args.firstOrNull() == "init") return 0
        Quarkus.waitForExit()
        return 0
    }
}
