package com.biobeat.run

import com.biobeat.run.ui.IntervalSegmentVisual
import com.biobeat.run.ui.intervalSegmentVisual
import kotlin.test.Test
import kotlin.test.assertEquals

class IntervalTimelineTest {
    @Test
    fun completedActiveAndUpcomingSegmentsAreDistinct() {
        assertEquals(IntervalSegmentVisual.Completed, intervalSegmentVisual(0, 2))
        assertEquals(IntervalSegmentVisual.Completed, intervalSegmentVisual(1, 2))
        assertEquals(IntervalSegmentVisual.Active, intervalSegmentVisual(2, 2))
        assertEquals(IntervalSegmentVisual.Upcoming, intervalSegmentVisual(3, 2))
        assertEquals(IntervalSegmentVisual.Active, intervalSegmentVisual(0, 0))
        assertEquals(IntervalSegmentVisual.Upcoming, intervalSegmentVisual(1, 0))
    }
}
