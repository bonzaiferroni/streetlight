package streetlight.model

import kampfire.api.*
import kampfire.model.EmailChange
import kampfire.model.PasswordChange
import kampfire.model.PasswordResetRequest
import kampfire.model.PasswordVerification
import kampfire.model.SpeechRequest
import kampfire.model.Url
import koala.Image
import koala.model.DocId
import koala.model.DocTableItem
import streetlight.model.data.*
import streetlight.model.data.Feedback as FeedbackDto
import streetlight.model.music.*

/**
 * The endpoints of the Streetlight API, as a tree of nodes under `/api/v1`. Both the server and the web client
 * bind to these objects.
 */
object Api: ApiNode(ApiNode(null, "api"), "v1") {

    object Content: ApiNode(this) {
        object Home: GetEndpoint<HomeContent>(this) {
            val feed = enumParamOf<FeedType>("feed")
        }
        object CityFeed: GetEndpoint<CityFeedContent>(this) {
            val feed = enumParamOf<FeedType>("feed")
        }
        object GalaxyFeed: GetEndpoint<GalaxyFeedContent>(this) {
            val feed = enumParamOf<FeedType>("feed")
        }
        object StarFeed: GetEndpoint<StarFeedContent>(this)
    }

    object Events: GetEndpoint<List<Event>>(this) {
        object ReadId: GetByIdEndpoint<EventId, Event>(this)
        object CreateEvent: PostEndpoint<EventEdit, Event>(this)
        object UpdateEvent: PostEndpoint<EventEdit, Event>(this)
        object Delete: DeleteEndpoint<EventId>(this)
        object QueryMap: QueryEndpoint<MapQueryLegacy, List<EventLocation>>(this)
        object ReadUpdaterContent: GetByIdEndpoint<Slug, EventUpdaterContent>(this)
        // object UserEvents: ApiDaoEndpoint<Event, EventId, NewEvent>(this, "user")

        object ParseMultiEvents: PostEndpoint<ParseRequest, MultiEventParseResponse>(this)
        object ParseSingleEvent: PostEndpoint<ParseRequest, EventEdit>(this)

        object AtLocation: GetByIdEndpoint<Slug, List<Event>>(this)
        object ReadEventLocations: PostEndpoint<List<EventId>, List<EventLocation>>(this)
        object ReadLights: GetEndpoint<List<EventId>>(this)
        object ReadSlug: GetByIdEndpoint<Slug, EventLocation>(this)
    }

    object Locations: GetByIdEndpoint<LocationId, Location>(this) {
        object ReadLocation: GetByIdEndpoint<Slug, Location>(this)
        object ReadUpdaterContent: GetByIdEndpoint<Slug, LocationUpdaterContent>(this)
        object ReadContent: GetByIdEndpoint<Slug, LocationContent>(this)

        object CreateLocation: PostEndpoint<LocationEdit, Location>(this)
        object UpdateLocation: PostEndpoint<LocationEdit, Location>(this)
        object Search: GetEndpoint<List<Location>>(this) {
            val query = stringParamOf("q")
            val city = stringOrNullParamOf("city")
            val state = stringOrNullParamOf("state")
            val limit = intParamOf("limit")
        }
        object Match: GetEndpoint<List<Location>>(this) {
            val name = stringParamOf("name")
            val address = stringOrNullParamOf("address")
            val city = stringOrNullParamOf("city")
        }
        object ReadTop: GetEndpoint<List<Location>>(this) {
            val count = intParamOf("count")
        }
        object ReadHosted: GetEndpoint<List<Location>>(this)
        object ReadHostedConfigs: GetEndpoint<List<LocationConfigContent>>(this)
        object ReadConfigContent: GetByIdEndpoint<LocationId, LocationConfigContent>(this)
        object ParseEventSchema: PostEndpoint<Url, List<SelectorSchema>>(this)
        object UpdateConfig: PostEndpoint<LocationConfig, Unit>(this)
        object ReadGatherStatus: GetByIdEndpoint<LocationId, GatherEventStatus>(this)
        object UpdateParseConfig: PostEndpoint<ParseConfig, Unit>(this)
        object UploadSchemas: PostEndpoint<UrlSchemas, Unit>(this)
        object UpdateSubdomain: PostEndpoint<SubdomainConfig, Unit>(this)
        object CheckSubdomain: PostEndpoint<SubdomainConfig, Boolean>(this)
        object ReadSubdomainContent: GetByIdEndpoint<Slug, LocationContent>(this)
    }

    object RequestBox: PostEndpoint<NewRequest, RequestId>(this)

    object Speech: ApiNode(this), SpeechApi {
        override val wav = PostEndpoint<SpeechRequest, ByteArray>(this, "wav")
        override val url = PostEndpoint<SpeechRequest, String>(this, "url")
    }

    object Gtfs: ApiNode(this) {
        object VehiclePosition: GetEndpoint<Unit>(this, "VehiclePosition.pb")
        object Routes: GetEndpoint<AreaTransit>(this)
        object TransitState: GetEndpoint<AreaTransitState?>(this) {
            val timestamp = longParamOf("timestamp")
        }
    }

    object Users: ApiNode(this) {
        object Files: GetEndpoint<List<Url>>(this)
        object Skills: GetEndpoint<List<Skill>>(this)
        object EditSkill: PostEndpoint<SkillEdit, Skill>(this)
        object UploadAvatar: PostEndpoint<ByteArray, String>(this)
        object UploadImage: PostEndpoint<ByteArray, Image>(this)
        object UploadAudio: PostEndpoint<ByteArray, Audio>(this)
    }

    object Messages: ApiNode(this) {
        object SendNew: PostEndpoint<NewMessage, Unit>(this)
        object SendReply: PostEndpoint<ReplyMessage, Unit>(this)
        object Inbox: GetEndpoint<InboxContent>(this)
        object ReadChatMessages: PostEndpoint<ChatMessageRequest, List<Message>>(this)
        object ReadChats: PostEndpoint<ChatRequest, List<ChatPreview>>(this)
        object ArchiveChat: PostEndpoint<ChatId, Unit>(this)
        object UnarchiveChat: PostEndpoint<ChatId, Unit>(this)
        object ReadChatPreview: GetByIdEndpoint<ChatId, ChatPreview>(this)
    }

    object Omni: ApiNode(this) {
        object Log: ApiNode(this)
    }

    object Posts: ApiNode(this) {
        object SpiritVision: ApiNode(this)

        object ReadMapQuery: GetEndpoint<EntityFeed>(this), MapEndpoint {
            override val viewParam = geoRectParamOf(MapEndpoint.ViewParam)
            override val seenParam = geoRectArrayOf(MapEndpoint.SeenParam)
            override val recordIdParam = uuidParamOf(MapEndpoint.RecordIdParam)
            override val scoreParam = doubleParamOf(MapEndpoint.ScoreParam)
        }
    }

    object Galaxies: ApiNode(this) {
        object CreateGalaxy: PostEndpoint<GalaxyEdit, Slug>(this)
        object UpdateGalaxy: PostEndpoint<GalaxyEdit, Slug>(this)
        object Top: GetEndpoint<List<Galaxy>>(this)
        object ReadGalaxies: PostEndpoint<List<GalaxyId>, List<Galaxy>>(this)
        object ReadUserGalaxies: GetEndpoint<List<Galaxy>>(this)
        object ReadGalaxySlug: GetByIdEndpoint<Slug, Galaxy>(this)
        object ReadGalaxyId: GetByIdEndpoint<GalaxyId, Galaxy>(this)
        object ReadContent: GetByIdEndpoint<Slug, GalaxyContent>(this)
        object ReadConfig: GetByIdEndpoint<Slug, GalaxyConfig>(this)
        object CreatePost: PostEndpoint<PostEdit, Post>(this)
        object UpdatePost: PostEndpoint<PostEdit, Post>(this)
        object ReadMultiPosts: PostEndpoint<List<GalaxyId>, List<Entity>>(this)
        object ReadPostId: GetByIdEndpoint<PostId, Entity>(this)
        object ReadLights: GetEndpoint<List<GalaxyId>>(this)
        object RemovePost: PostEndpoint<PostId, Boolean>(this)
        object UpdateMark: PostEndpoint<MarkUpdate, Unit>(this)
    }

    object Feeds: ApiNode(this) {
        /** The page of a feed, by its source and cursor. */
        object Read: PostEndpoint<FeedRequest, EntityFeed>(this)
    }

    object Entities: ApiNode(this) {
        /** The whole entity of the record of [type] at [slug]. */
        object Read: GetEndpoint<Entity>(this) {
            val type = enumParamOf<PostType>("type")
            val slug = stringParamOf("slug")
        }
    }

    object Medias: ApiNode(this, "media") {
        object ReadMedia: GetByIdEndpoint<Slug, Media>(this)
        object CreateMedia: PostEndpoint<MediaEdit, Media>(this)
        object UpdateMedia: PostEndpoint<MediaEdit, Media>(this)
        object ReadSkillIds: GetByIdEndpoint<MediaId, List<SkillId>>(this)
    }

    object Cities: ApiNode(this) {
        object ReadTopCities: GetEndpoint<List<City>>(this)
        object ReadCity: GetByIdEndpoint<Slug, City>(this)
        object ReadCityPosts: GetByIdEndpoint<Slug, List<Entity>>(this)
        object ReadContent: GetByIdEndpoint<Slug, CityContent>(this) {
            val feed = enumParamOf<FeedType>("feed")
        }
        object UpdateCity: PostEndpoint<CityEdit, City>(this)


        object Search: GetEndpoint<List<City>>(this) {
            val query = stringParamOf("name")
            val country = stringParamOf("country")
            val limit = intParamOf("limit")
        }

        object SearchLocation: GetEndpoint<List<Location>>(this) {
            val query = stringParamOf("name")
            val city = stringParamOf("city")
            val state = stringParamOf("state")
            val limit = intParamOf("limit")
        }
    }

    object EarthNode: ApiNode(this, "earth") {
        object Query: GetEndpoint<EntityFeed>(this), MapEndpoint {
            override val viewParam = geoRectParamOf(MapEndpoint.ViewParam)
            override val seenParam = geoRectArrayOf(MapEndpoint.SeenParam)
            override val recordIdParam = uuidParamOf(MapEndpoint.RecordIdParam)
            override val scoreParam = doubleParamOf(MapEndpoint.ScoreParam)
            override val tagParam = intParamOf(MapEndpoint.TagParam)
            override val searchParam = stringParamOf(MapEndpoint.SearchParam)
        }
        object Inflate: GetEndpoint<List<Entity>>(this) {
            val locationIdParam = tableIdParamOf("locationId") { LocationId(it) }
            val tagParam = intParamOf("tag")
            val searchParam = stringParamOf("search")
        }
    }

    object Stars: ApiNode(this) {
        object ValidateLogin: GetEndpoint<Star>(this)
        object EditLight: PostEndpoint<EditLightRequest, Boolean>(this)
        object PendingEdits: GetEndpoint<List<EditLog>>(this)
        object ReadAccount: GetEndpoint<Account>(this)
        object UpdateProfile: PostEndpoint<StarEdit, Star>(this)

        object ReadStarContent: GetEndpoint<StarContent>(this) {
            val username = usernameParamOf("username")
        }
        object ReadProfileConfig: GetEndpoint<ProfileConfig>(this)
        object CreateLead: PostEndpoint<StarLead, LeadId>(this)
        object Block: PostEndpoint<Username, Unit>(this)
        object Unblock: PostEndpoint<Username, Unit>(this)
    }

    object AccountAction: ApiNode(this) {
        object ResetPassword: PostEndpoint<EmailAddress, Unit>(this) {
            object Redemption: PostEndpoint<PasswordResetRequest, String>(this)
        }
        object AccountNotOwned: PostEndpoint<Unit, Unit>(this)
        object LockdownAccount: PostEndpoint<Unit, Unit>(this)
        object RemoveEmail: PostEndpoint<PasswordVerification, Unit>(this)
        object VerifyExistingEmail: PostEndpoint<Unit, Unit>(this) {
            object CheckStatus: GetEndpoint<Boolean>(this)
        }
        object ChangePassword: PostEndpoint<PasswordChange, Unit>(this)
        object ChangeEmail: PostEndpoint<EmailChange, Unit>(this)
        /** Sets whether the caller's posts are deleted with their account. */
        object UpdateSweepPosts: PostEndpoint<Boolean, Unit>(this)
        /** Deletes the caller's account at once, with their password unless they are a guest. */
        object DeleteAccount: PostEndpoint<PasswordVerification, Unit>(this)
    }

    object Agents: ApiNode(this) {
        /** Creates the caller's agent, named by the username sent with the ending of an agent added. */
        object Create: PostEndpoint<Username, AgentKey>(this)
        object Read: GetEndpoint<AgentStatus?>(this)
        /** Replaces the key of the caller's agent, ending the sessions of the last one. */
        object RenewKey: PostEndpoint<Unit, AgentKey>(this)
        object ShutOff: PostEndpoint<Unit, Unit>(this)
    }

    object Sellers: ApiNode(this) {
        object Onboard: PostEndpoint<SellerOnboarding, Url>(this) {
            object Refresh: ApiNode(this)
        }
        object ReadStatus: GetEndpoint<SellerStatus?>(this)
    }

    object Payments: ApiNode(this) {
        object ReadMine: GetEndpoint<List<Payment>>(this)
        object Create: PostEndpoint<PaymentEdit, Payment>(this)
    }

    object Customers: ApiNode(this) {
        object ReadMine: GetEndpoint<List<Customer>>(this)
    }

    object Offerings: ApiNode(this) {
        object ReadMine: GetEndpoint<List<Offering>>(this)
        object Read: GetByIdEndpoint<OfferingId, Offering>(this)
        object Create: PostEndpoint<OfferingEdit, Offering>(this)
        object Update: PostEndpoint<OfferingEdit, Offering>(this)
        object ReadSkillIds: GetByIdEndpoint<OfferingId, List<SkillId>>(this)
    }

    object Musics: ApiNode(this) {
        object Read: GetByIdEndpoint<MusicId, MusicShareContent?>(this)
        object Share: PostEndpoint<MusicShareContent, MusicShareContent>(this)
    }

    object Skills: ApiNode(this) {
        object ReadContent: GetByIdEndpoint<SkillId, SkillContent>(this)
    }

    object Docs: GetByIdEndpoint<DocId, DocContent>(this)
    object DocsTable: GetEndpoint<List<DocTableItem>>(this)

    object Talk: ApiNode(this) {
        object ReadGalaxy: GetByIdEndpoint<GalaxyId, List<Comment>>(this)
        object ReadHistory: GetEndpoint<List<Comment>>(this) {
            val spaceId = uuidParamOf("space-id")
            val spaceType = enumParamOf<SpaceType>("space-type")
        }
        object Connect: ApiNode(this)
        object CreateComment: PostEndpoint<NewComment, CommentId>(this)
        object UpdateComment: PostEndpoint<UpdatedComment, Boolean>(this)
        object DeleteComment: PostEndpoint<DeletedComment, Boolean>(this)
    }

    object Tasks: ApiNode(this) {
        object ReadStarTasks: GetEndpoint<List<TaskContent>>(this)
        object ReadStarTask: GetByIdEndpoint<TaskId, TaskContent>(this)
        object CompleteTask: PostEndpoint<TaskCompletion, Boolean>(this)
    }

    object Feedback: ApiNode(this) {
        object Feed: GetEndpoint<List<FeedbackDto>>(this)
        object Create: PostEndpoint<FeedbackEdit, Unit>(this)
    }

    /** Every host claim on a location or an event, for admins. */
    object HostClaims: GetEndpoint<List<HostClaim>>(this)

    object Flags: ApiNode(this) {
        object Create: PostEndpoint<NewFlag, Unit>(this)
        object ReadPolicies: GetEndpoint<List<Policy>>(this)
        object ReadOpen: GetEndpoint<List<FlagReport>>(this)
        object Resolve: PostEndpoint<FlagId, Unit>(this)
    }

    object Bugs: ApiNode(this) {
        object Report: PostEndpoint<BugEdit, Unit>(this)
    }

    object Status: ApiNode(this) {
        object Feed: GetEndpoint<SiteStatusFeed>(this) {
            val resolution = enumParamOf<MetricResolution>("resolution")
        }
        object ReadLast: GetEndpoint<SiteStatus>(this) {
            val resolution = enumParamOf<MetricResolution>("resolution")
        }
    }
}