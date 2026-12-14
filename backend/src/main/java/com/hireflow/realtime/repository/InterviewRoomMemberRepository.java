package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.InterviewRoomMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewRoomMemberRepository extends JpaRepository<InterviewRoomMember, Long> {
    List<InterviewRoomMember> findByRoomId(Long roomId);
    Optional<InterviewRoomMember> findByRoomIdAndUserId(Long roomId, Long userId);
}
