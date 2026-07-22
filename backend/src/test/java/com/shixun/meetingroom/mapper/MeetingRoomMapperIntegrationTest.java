package com.shixun.meetingroom.mapper;

import com.shixun.meetingroom.entity.MeetingRoom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingRoomMapperIntegrationTest {

    private static final long MANAGER_ID = 501L;
    private static final long ROOM_ID = 601L;

    @Autowired
    private MeetingRoomMapper meetingRoomMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedManager() {
        jdbcTemplate.update("""
                INSERT INTO sys_user
                    (id, username, password_hash, real_name, role_id, department, status, deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, MANAGER_ID, "room-manager", "test-hash", "Room Manager", 1L,
                "Test Department", 1, 0);
    }

    @Test
    void roomRowCanBeSelectedForUpdate() {
        insertRoom(ROOM_ID, "Lockable Room", "Main Building");

        MeetingRoom locked = meetingRoomMapper.selectByIdForUpdate(ROOM_ID);

        assertThat(locked).isNotNull();
        assertThat(locked.getId()).isEqualTo(ROOM_ID);
        assertThat(locked.getRoomName()).isEqualTo("Lockable Room");
    }

    @Test
    void selectBuildingsReturnsDistinctSortedValues() {
        insertRoom(ROOM_ID, "Beta One", "Beta Building");
        insertRoom(ROOM_ID + 1, "Alpha One", "Alpha Building");
        insertRoom(ROOM_ID + 2, "Alpha Two", "Alpha Building");
        insertRoom(ROOM_ID + 3, "Blank Building", "   ");

        assertThat(meetingRoomMapper.selectBuildings())
                .containsExactly("Alpha Building", "Beta Building");
    }

    private void insertRoom(long id, String roomName, String building) {
        jdbcTemplate.update("""
                INSERT INTO meeting_room
                    (id, room_name, building, floor_no, capacity, manager_id, status, deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, roomName, building, 2, 20, MANAGER_ID, "AVAILABLE", 0);
    }
}
