package assistant.mobile.android

import assistant.mobile.design.R as DesignR
import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyDetail
import assistant.mobile.ui.FamilyScreen

internal val FamilyScreen.title: Int
    get() = when (this) {
        FamilyScreen.Today -> DesignR.string.nav_today
        FamilyScreen.Assistant -> DesignR.string.nav_assistant
        FamilyScreen.Health -> DesignR.string.widgets_health
        FamilyScreen.Food -> DesignR.string.nav_food
        FamilyScreen.FoodStats -> DesignR.string.stats_title
        FamilyScreen.Tasks -> DesignR.string.nav_tasks
        FamilyScreen.Timers -> DesignR.string.nav_timers
        FamilyScreen.Notifications -> DesignR.string.notifications_title
        FamilyScreen.Circle -> DesignR.string.nav_circle
        FamilyScreen.Friends -> DesignR.string.circle_friends
        FamilyScreen.Shared -> DesignR.string.shared_title
        FamilyScreen.Spaces -> DesignR.string.circle_spaces
        FamilyScreen.SharedLists -> DesignR.string.sharing_lists
        FamilyScreen.Challenges -> DesignR.string.circle_challenges
        FamilyScreen.Activity -> DesignR.string.nav_activity
        FamilyScreen.Places -> DesignR.string.nav_places
        FamilyScreen.Personal -> DesignR.string.nav_personal
        FamilyScreen.BodyAtlas -> DesignR.string.personal_atlas_title
        FamilyScreen.Profile -> DesignR.string.personal_profile
        FamilyScreen.PersonalHistory -> DesignR.string.personal_history
        FamilyScreen.Sources -> DesignR.string.sources_title
        FamilyScreen.Goals -> DesignR.string.sources_goals
        FamilyScreen.Recordings -> DesignR.string.nav_recordings
        FamilyScreen.Settings -> DesignR.string.nav_settings
        FamilyScreen.Management -> DesignR.string.settings_admin
        FamilyScreen.ManagementUsers -> DesignR.string.admin_users
        FamilyScreen.Moderation -> DesignR.string.moderation_title
        FamilyScreen.Audit -> DesignR.string.admin_audit_title
        FamilyScreen.SpeechSettings -> DesignR.string.speech_settings_title
        FamilyScreen.SharingSettings -> DesignR.string.settings_sharing
        FamilyScreen.Devices -> DesignR.string.settings_devices
        FamilyScreen.NotificationSettings -> DesignR.string.notification_settings_title
        FamilyScreen.LocationSettings -> DesignR.string.location_settings_title
        FamilyScreen.Capabilities -> DesignR.string.settings_capabilities
        FamilyScreen.Login -> DesignR.string.auth_title
        FamilyScreen.Welcome -> DesignR.string.auth_invite_title
        FamilyScreen.NoAccess -> DesignR.string.state_no_access_title
        FamilyScreen.UnknownLink -> DesignR.string.app_not_found
        FamilyScreen.AccountDeletion -> DesignR.string.account_deletion_title
    }

internal val FamilyDetail.title: Int
    get() = when (this) {
        FamilyDetail.AssistantMessage -> DesignR.string.nav_assistant
        FamilyDetail.Task -> DesignR.string.nav_tasks
        FamilyDetail.Channel -> DesignR.string.nav_circle
        FamilyDetail.Space -> DesignR.string.circle_spaces
        FamilyDetail.SpaceMembers -> DesignR.string.circle_members
        FamilyDetail.SpaceChallenges -> DesignR.string.circle_challenges
        FamilyDetail.SharedList -> DesignR.string.sharing_lists
        FamilyDetail.ListAccess -> DesignR.string.circle_list_access
        FamilyDetail.Challenge -> DesignR.string.circle_challenges
        FamilyDetail.ActivitySession -> DesignR.string.nav_activity
        FamilyDetail.PlacesDay -> DesignR.string.nav_places
        FamilyDetail.PersonalSource -> DesignR.string.sources_title
        FamilyDetail.PersonalSourceRow -> DesignR.string.sources_title
        FamilyDetail.Device -> DesignR.string.settings_devices
        FamilyDetail.PluginScreen -> DesignR.string.plugins_title
    }
