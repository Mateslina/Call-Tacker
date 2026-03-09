package cz.cvut.fit.calltracker.core.telecom.contacts

import cz.cvut.fit.calltracker.core.telecom.model.CallerInfo

interface CallerInfoResolver {
    fun resolve(number: String?): CallerInfo
}