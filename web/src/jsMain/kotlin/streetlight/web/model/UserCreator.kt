package streetlight.web.model

import koala.model.Toaster
import kampfire.api.Username
import kampfire.api.UsernameCase
import kampfire.api.obfuscatePassword
import kampfire.api.toUsername
import kampfire.api.toValidOutcome
import kampfire.model.AccountType
import kampfire.model.Labeled
import kampfire.model.PrintLnMessenger
import kampfire.model.SignUpRequest
import kampfire.model.toDataOr
import kampfire.model.toDataOrNull
import koala.model.MessageStore
import kampfire.model.mutableTapOf
import kampfire.model.tapOf
import kampfire.model.storeOf
import koala.SvgFile
import koala.SvgPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import streetlight.model.data.Account
import streetlight.model.io.ApiClient

/** Creates a guest or registered account and signs in. */
class UserCreator(
    private val scope: CoroutineScope,
    private val gate: SessionClient,
    private val cred: CredentialStore,
    private val api: ApiClient,
    private val toaster: Toaster,
) {
    private val state = storeOf(UserCreatorState())
    val stateNow get() = state.now
    val stateFlow = state.flow

    val emailEditor = EmailEditor(null, scope)
    val passwordEditor = PasswordEditor()
    val messages = MessageStore()

    val usernameField = state.mutableTapOf({ it.username }) { copy(username = it) }
    val rollCaseField = state.mutableTapOf({ it.rollCase }) { copy(rollCase = it) }
    val isValidField = state.tapOf { it.isValid }
    val createdAccountState = state.tapOf { it.createdAccount }
    val guestField = state.mutableTapOf({ it.guestUsername }) { copy(guestUsername = it) }

    val minAgeField = state.mutableTapOf({ it.isMinimumAge }) { copy(isMinimumAge = it) }

    init {
        scope.launch {
            val username = api.user.checkGuest().toDataOr(PrintLnMessenger) { return@launch }
            state.set { copy(guestUsername = username) }
        }
    }

    fun rollUsername() = scope.launch {
        val username = api.user.rollUsername(stateNow.rollCase).toDataOr(toaster) { return@launch }
        state.set { copy(username = username.value)}
    }

    fun setUsername(username: String) = state.set { copy(username = username) }

    fun createAccount(accountType: AccountType) {
        val username = stateNow.username.trim().toUsername().toValidOutcome().toDataOr(messages) { return }
        val email = emailEditor.getOutcome().toDataOr { return }
        val password = when (accountType) {
            AccountType.Guest -> null
            AccountType.Registered -> passwordEditor.getOutcome().toDataOr(messages) { return }
            AccountType.Daemon, AccountType.Agent -> return
        }

        val request = SignUpRequest(
            username = username,
            password = password?.obfuscatePassword(),
            email = email,
            accountType = accountType,
            stayLoggedIn = true
        )
        messages.deliver("Creating account...")
        scope.launch {
            api.user.createUser(request).toDataOr(messages) { return@launch }
            cred.followUpAuth(true)
            // set before the sign-in, so a view knows the star is new
            api.star.readAccount().toDataOrNull(PrintLnMessenger)?.let { account ->
                state.set { copy(createdAccount = account) }
            }
            gate.signIn(messages)
            if (accountType == AccountType.Guest) {
                state.set { copy(guestUsername = username) }
            }
        }
    }
}

data class UserCreatorState(
    val username: String = "",
    val rollCase: UsernameCase = UsernameCase.Pascal,
    val isMinimumAge: Boolean = false,
    val guestUsername: Username? = null,
    val createdAccount: Account? = null,
) {
    val isValid get() = isMinimumAge && username.toUsername().toValidOutcome().isOk

    companion object {
        const val MINIMUM_AGE = 17
    }
}

enum class SignInPath(val svg: SvgPack, label: String? = null): Labeled {
    Guest(SvgFile.Ghost),
    Register(SvgFile.UserPlus);

    override val label = label ?: name
}