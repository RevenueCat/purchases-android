package com.revenuecat.purchases.identity

/** Whether an IAM login links the new identity to the current user. */
internal enum class IdentityLinking {
    /** The new identity replaces the current user. */
    REPLACE,

    /** The new identity is linked to the current user, by sending the current user's ID token as `link_to_id`. */
    LINK,
}
