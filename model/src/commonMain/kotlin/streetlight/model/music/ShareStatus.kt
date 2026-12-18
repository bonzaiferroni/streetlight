package streetlight.model.music

import kotlinx.serialization.Serializable

/** Whether the notation of a music on the server is shared. A `Private` one holds no more than its details. */
@Serializable
enum class ShareStatus { Private, Public }
