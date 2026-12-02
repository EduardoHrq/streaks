package app.streaks.bootstrap

import app.streaks.application.entry.DeleteEntry
import app.streaks.application.entry.EntryRepository
import app.streaks.application.entry.IdempotencyStore
import app.streaks.application.entry.IncrementEntry
import app.streaks.application.entry.SetEntry
import app.streaks.application.habit.CreateHabit
import app.streaks.application.habit.DeleteHabit
import app.streaks.application.habit.HabitRepository
import app.streaks.application.habit.ListHabits
import app.streaks.application.habit.ReorderHabits
import app.streaks.application.habit.UpdateHabit
import app.streaks.application.today.GetHabitHistory
import app.streaks.application.today.GetHabitStats
import app.streaks.application.today.GetToday
import app.streaks.application.user.CheckSession
import app.streaks.application.user.EnsureInitialUser
import app.streaks.application.user.GetMe
import app.streaks.application.user.Login
import app.streaks.application.user.LoginFailures
import app.streaks.application.user.Logout
import app.streaks.application.user.LogoutEverywhere
import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.RenewSession
import app.streaks.application.user.SessionStore
import app.streaks.application.user.TokenIssuer
import app.streaks.application.user.UpdateSettings
import app.streaks.application.user.UserRepository
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton
import java.time.Clock

/** Liga os casos de uso (Kotlin puro) às implementações das portas. */
@Singleton
class UseCaseProducers {
    @Produces @Singleton fun clock(): Clock = Clock.systemUTC()

    @Produces @Singleton fun createHabit(h: HabitRepository, c: Clock) = CreateHabit(h, c)
    @Produces @Singleton fun updateHabit(h: HabitRepository, c: Clock) = UpdateHabit(h, c)
    @Produces @Singleton fun deleteHabit(h: HabitRepository) = DeleteHabit(h)
    @Produces @Singleton fun reorderHabits(h: HabitRepository) = ReorderHabits(h)
    @Produces @Singleton fun listHabits(h: HabitRepository) = ListHabits(h)
    @Produces @Singleton fun setEntry(h: HabitRepository, e: EntryRepository, c: Clock) = SetEntry(h, e, c)
    @Produces @Singleton fun incrementEntry(h: HabitRepository, e: EntryRepository, i: IdempotencyStore, c: Clock) =
        IncrementEntry(h, e, i, c)
    @Produces @Singleton fun deleteEntry(h: HabitRepository, e: EntryRepository, c: Clock) = DeleteEntry(h, e, c)
    @Produces @Singleton fun getToday(h: HabitRepository, e: EntryRepository, c: Clock) = GetToday(h, e, c)
    @Produces @Singleton fun getHabitHistory(h: HabitRepository, e: EntryRepository, c: Clock) = GetHabitHistory(h, e, c)
    @Produces @Singleton fun getHabitStats(h: HabitRepository, e: EntryRepository, c: Clock) = GetHabitStats(h, e, c)

    @Produces @Singleton fun login(u: UserRepository, p: PasswordHasher, t: TokenIssuer, s: SessionStore, f: LoginFailures, c: Clock) =
        Login(u, p, t, s, f, c)
    @Produces @Singleton fun checkSession(s: SessionStore, c: Clock) = CheckSession(s, c)
    @Produces @Singleton fun renewSession(s: SessionStore, t: TokenIssuer, c: Clock) = RenewSession(s, t, c)
    @Produces @Singleton fun logout(s: SessionStore) = Logout(s)
    @Produces @Singleton fun logoutEverywhere(s: SessionStore) = LogoutEverywhere(s)
    @Produces @Singleton fun getMe(u: UserRepository) = GetMe(u)
    @Produces @Singleton fun updateSettings(u: UserRepository) = UpdateSettings(u)
    @Produces @Singleton fun ensureInitialUser(u: UserRepository, p: PasswordHasher) = EnsureInitialUser(u, p)
}
