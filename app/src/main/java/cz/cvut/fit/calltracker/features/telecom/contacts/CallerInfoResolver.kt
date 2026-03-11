package cz.cvut.fit.calltracker.features.telecom.contacts

import cz.cvut.fit.calltracker.features.telecom.model.CallerInfo

interface CallerInfoResolver {
    fun resolve(number: String?): CallerInfo
}