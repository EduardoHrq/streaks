package app.streaks.bootstrap

import app.streaks.application.user.EnsureInitialUser
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.event.Observes
import jakarta.inject.Singleton
import org.eclipse.microprofile.config.inject.ConfigProperty
import java.util.Optional

/** Cria o primeiro usuário a partir de STREAKS_ADMIN_EMAIL / STREAKS_ADMIN_PASSWORD, se o banco estiver vazio. */
@Singleton
class InitialUserStartup(
    private val ensure: EnsureInitialUser,
    @param:ConfigProperty(name = "streaks.admin.email") private val email: Optional<String>,
    @param:ConfigProperty(name = "streaks.admin.password") private val password: Optional<String>,
) {
    fun onStart(@Observes event: StartupEvent) = ensure(email.orElse(null), password.orElse(null))
}
