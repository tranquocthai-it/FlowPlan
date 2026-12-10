package com.flowplan.assistant.web;

import com.flowplan.assistant.domain.TimeConflict;
import com.flowplan.schedule.web.EventDto;

/** Hai sự kiện trùng giờ trong một ngày, kèm giờ gợi ý để dời sự kiện sau. */
public record ConflictDto(
        String date,
        EventDto first,
        EventDto second,
        String overlapStart,
        String overlapEnd,
        String suggestedStartTime,
        String suggestedEndTime) {

    public static ConflictDto from(TimeConflict c) {
        return new ConflictDto(
                c.getDateStr(),
                EventDto.from(c.getItemA()),
                EventDto.from(c.getItemB()),
                c.getOverlapStart(),
                c.getOverlapEnd(),
                c.getSuggestedStartTime(),
                c.getSuggestedEndTime());
    }
}
