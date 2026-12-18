package com.example.data.maps

import org.junit.Assert.assertEquals
import org.junit.Test

class ManeuverDirectionPolicyTest {
    @Test fun explicitTurnsMatchProviderInstructions() {
        assertEquals(ManeuverDirection.LEFT, ManeuverDirectionPolicy.resolve("Turn left onto Kalidas Road"))
        assertEquals(ManeuverDirection.RIGHT, ManeuverDirectionPolicy.resolve("Turn RIGHT onto Main Road"))
        assertEquals(ManeuverDirection.LEFT, ManeuverDirectionPolicy.resolve("In 48 m, turn left"))
        assertEquals(ManeuverDirection.SLIGHT_RIGHT, ManeuverDirectionPolicy.resolve("Turn slight right onto NH 48"))
        assertEquals(ManeuverDirection.SHARP_LEFT, ManeuverDirectionPolicy.resolve("Turn sharp left onto Main Road"))
        assertEquals(ManeuverDirection.STRAIGHT, ManeuverDirectionPolicy.resolve("Continue straight"))
    }

    @Test fun doesNotInferFromRoadNamesOrLaterInstructions() {
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Continue to Left Bank Road"))
        assertEquals(ManeuverDirection.NORTH, ManeuverDirectionPolicy.resolve("Head north, then turn right"))
        assertEquals(ManeuverDirection.LEFT, ManeuverDirectionPolicy.resolve("Turn left, then turn right"))
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Turn onto Right Lane"))
    }

    @Test fun explicitCardinalHeadingsDoNotBecomeTurns() {
        assertEquals(ManeuverDirection.WEST, ManeuverDirectionPolicy.resolve("Head west"))
        assertEquals(ManeuverDirection.NORTH_EAST, ManeuverDirectionPolicy.resolve("Head northeast onto Main Road"))
        assertEquals(ManeuverDirection.SOUTH_WEST, ManeuverDirectionPolicy.resolve("In 30 m, head southwest"))
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Head west or east"))
    }

    @Test fun recordedAndDirectionalManeuversResolve() {
        assertEquals(ManeuverDirection.SLIGHT_RIGHT, ManeuverDirectionPolicy.resolve("Slight right toward Gangtal Benji Rd"))
        assertEquals(ManeuverDirection.SLIGHT_LEFT, ManeuverDirectionPolicy.resolve("Keep left"))
        assertEquals(ManeuverDirection.SLIGHT_RIGHT, ManeuverDirectionPolicy.resolve("600 m · 600 m · Bear right"))
        assertEquals(ManeuverDirection.SHARP_LEFT, ManeuverDirectionPolicy.resolve("Sharp left"))
        assertEquals(ManeuverDirection.U_TURN_LEFT, ManeuverDirectionPolicy.resolve("Make a left U-turn"))
        assertEquals(ManeuverDirection.ARRIVAL, ManeuverDirectionPolicy.resolve("Destination reached"))
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Keep left or right"))
    }

    @Test fun explicitRoundaboutAndExitNumbersAreRecognizedWithoutGuessing() {
        org.junit.Assert.assertTrue(ManeuverDirectionPolicy.isRoundabout("At the roundabout, take the 2nd exit"))
        assertEquals(2, ManeuverDirectionPolicy.roundaboutExit("At the roundabout, take the 2nd exit"))
        assertEquals(3, ManeuverDirectionPolicy.roundaboutExit("In 200 m, take the third exit at the roundabout"))
        assertEquals(null, ManeuverDirectionPolicy.roundaboutExit("Enter the roundabout"))
        org.junit.Assert.assertFalse(ManeuverDirectionPolicy.isRoundabout("Turn left onto Roundabout Road"))
    }

    @Test fun unsupportedOrAmbiguousManeuversStayNeutral() {
        listOf("", "No active route", "Take the second exit at the roundabout", "Make a U-turn", "Turn left or right", "Right Lane", "Left Bank Road").forEach {
            assertEquals(it, ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve(it))
        }
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Turn right", active = false))
    }

    @Test fun mappedRampsAndForksRetainTheLeadingSide() {
        assertEquals(ManeuverDirection.SLIGHT_RIGHT, ManeuverDirectionPolicy.resolve("Take the flyover ramp slight right onto NH 9"))
        assertEquals(ManeuverDirection.SLIGHT_LEFT, ManeuverDirectionPolicy.resolve("Take the exit ramp left onto Sector 18"))
        assertEquals(ManeuverDirection.SLIGHT_RIGHT, ManeuverDirectionPolicy.resolve("Keep to the right at the fork"))
        assertEquals(ManeuverDirection.UNKNOWN, ManeuverDirectionPolicy.resolve("Take the ramp onto Left Bank Road"))
    }

    @Test fun circleExitComesFromThisManeuverOnly() {
        val label = ManeuverDirectionPolicy.circleInstruction(3, " onto NH 9")
        assertEquals("At the roundabout, take exit 3 onto NH 9", label)
        assertEquals(3, ManeuverDirectionPolicy.roundaboutExit(label))
        assertEquals(null, ManeuverDirectionPolicy.roundaboutExit("Enter the roundabout · then take exit 2"))
        assertEquals("Enter the roundabout", ManeuverDirectionPolicy.circleInstruction(-1, ""))
    }
}
