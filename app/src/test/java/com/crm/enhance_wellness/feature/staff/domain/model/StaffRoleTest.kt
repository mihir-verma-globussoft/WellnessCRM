package com.crm.enhance_wellness.feature.staff.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StaffRoleTest {

    @Test
    fun `parses roles case-insensitively and defaults to plain staff`() {
        assertEquals(StaffRole.ADMIN, StaffRole.from("ADMIN"))
        assertEquals(StaffRole.MANAGER, StaffRole.from("manager"))
        assertEquals(StaffRole.STAFF, StaffRole.from("USER"))
        assertEquals(StaffRole.STAFF, StaffRole.from(null))
        assertEquals(StaffRole.STAFF, StaffRole.from(""))
    }

    @Test
    fun `managers see the team but only admins review requests`() {
        assertTrue(StaffRole.MANAGER.canViewTeam)
        assertFalse(StaffRole.MANAGER.canReviewRequests)
        assertTrue(StaffRole.ADMIN.canViewTeam)
        assertTrue(StaffRole.ADMIN.canReviewRequests)
        assertFalse(StaffRole.STAFF.canViewTeam)
        assertFalse(StaffRole.STAFF.canReviewRequests)
    }
}
