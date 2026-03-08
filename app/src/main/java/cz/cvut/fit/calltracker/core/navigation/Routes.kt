package cz.cvut.fit.calltracker.core.navigation

sealed class Route(val route: String) {
    data object Dialpad : Route("dialpad")
    data object Recents : Route("recents")
    data object Contacts : Route("contacts")
}