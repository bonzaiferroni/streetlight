package streetlight.model.data

import kampfire.model.Labeled
import kotlinx.serialization.Serializable

/** An audience the connect page pitches Streetlight to. */
@Serializable
enum class OnboardType(override val label: String): Labeled {
    Business("Business"),
    Bard("Bard"),
    Tech("Tech"),
    Host("Host"),
}
