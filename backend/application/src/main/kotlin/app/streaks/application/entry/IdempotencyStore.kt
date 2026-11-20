package app.streaks.application.entry

import app.streaks.domain.shared.UserId

interface IdempotencyStore {
    /**
     * Na primeira vez que ([user], [key]) aparece, executa [action]; nas repetições executa [replay],
     * que só lê o estado atual. Registrar a chave e executar a ação são atômicos: se a ação falhar,
     * a chave não fica registrada. Nada é serializado, então funciona igual na JVM e na imagem nativa.
     */
    fun <T> once(user: UserId, key: String, action: () -> T, replay: () -> T): T
}
