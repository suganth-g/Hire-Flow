package com.hireflow.realtime.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.realtime.entity.*;
import com.hireflow.realtime.repository.*;
import com.hireflow.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class RealtimeInterviewService {

    public record RoomDto(Long id, Long interviewId, String roomCode, String interviewType, String status, boolean locked) {}
    public record RoomTokenDto(String token, String livekitUrl, String roomCode, String participantName) {}
    public record ChatMessageDto(Long id, String senderName, String senderEmail, String content, String messageType, Instant createdAt) {}
    public record RecordingDto(Long id, Long interviewId, String status, String storageUrl, Instant startedAt) {}
    public record ScorecardRequest(int overallScore, String recommendation, String strengths, String weaknesses, String suggestions, String writtenFeedback) {}
    public record ScorecardDto(Long id, String interviewerName, int overallScore, String recommendation, String strengths, String weaknesses, String suggestions, String writtenFeedback, Instant createdAt) {}

    private final InterviewRepository interviewRepository;
    private final InterviewRoomRepository roomRepository;
    private final InterviewRoomMemberRepository memberRepository;
    private final InterviewChatMessageRepository chatRepository;
    private final RecordingConsentRepository consentRepository;
    private final InterviewRecordingRepository recordingRepository;
    private final InterviewScorecardRepository scorecardRepository;
    private final LiveKitTokenService liveKitTokenService;
    private final UserService userService;

    public RealtimeInterviewService(
            InterviewRepository interviewRepository,
            InterviewRoomRepository roomRepository,
            InterviewRoomMemberRepository memberRepository,
            InterviewChatMessageRepository chatRepository,
            RecordingConsentRepository consentRepository,
            InterviewRecordingRepository recordingRepository,
            InterviewScorecardRepository scorecardRepository,
            LiveKitTokenService liveKitTokenService,
            UserService userService) {
        this.interviewRepository = interviewRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.chatRepository = chatRepository;
        this.consentRepository = consentRepository;
        this.recordingRepository = recordingRepository;
        this.scorecardRepository = scorecardRepository;
        this.liveKitTokenService = liveKitTokenService;
        this.userService = userService;
    }

    @Transactional
    public RoomDto createOrGetRoom(Long interviewId, String interviewType) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        InterviewRoom room = roomRepository.findByInterviewId(interviewId)
                .orElseGet(() -> {
                    InterviewRoom r = new InterviewRoom();
                    r.setInterview(interview);
                    r.setRoomCode(interview.getRoomId());
                    r.setInterviewType(interviewType != null ? interviewType.toUpperCase() : "TECHNICAL");
                    r.setStatus("ACTIVE");
                    return roomRepository.save(r);
                });
        return new RoomDto(room.getId(), interviewId, room.getRoomCode(), room.getInterviewType(), room.getStatus(), room.isLocked());
    }

    @Transactional
    public RoomDto joinRoom(String email, String roomCode) {
        User user = userService.getAuthenticatedUser(email);
        InterviewRoom room = roomRepository.findByRoomCode(roomCode)
                .orElseThrow(() -> new ResourceNotFoundException("Interview room not found"));
        if (room.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Room is locked");
        }
        InterviewRoomMember member = memberRepository.findByRoomIdAndUserId(room.getId(), user.getId())
                .orElseGet(() -> {
                    InterviewRoomMember m = new InterviewRoomMember();
                    m.setRoom(room);
                    m.setUser(user);
                    m.setRole("PARTICIPANT");
                    return m;
                });
        member.setAdmitted(true);
        member.setJoinedAt(Instant.now());
        member.setLeftAt(null);
        memberRepository.save(member);
        return new RoomDto(room.getId(), room.getInterview().getId(), room.getRoomCode(), room.getInterviewType(), room.getStatus(), room.isLocked());
    }

    @Transactional
    public void leaveRoom(String email, String roomCode) {
        User user = userService.getAuthenticatedUser(email);
        InterviewRoom room = roomRepository.findByRoomCode(roomCode)
                .orElseThrow(() -> new ResourceNotFoundException("Interview room not found"));
        memberRepository.findByRoomIdAndUserId(room.getId(), user.getId()).ifPresent(m -> {
            m.setLeftAt(Instant.now());
            memberRepository.save(m);
        });
    }

    @Transactional(readOnly = true)
    public RoomTokenDto getRoomToken(String email, String roomCode) {
        User user = userService.getAuthenticatedUser(email);
        InterviewRoom room = roomRepository.findByRoomCode(roomCode)
                .orElseThrow(() -> new ResourceNotFoundException("Interview room not found"));
        String token = liveKitTokenService.createRoomToken(room.getRoomCode(), String.valueOf(user.getId()), user.getFullName(), true);
        return new RoomTokenDto(token, liveKitTokenService.getLivekitUrl(), room.getRoomCode(), user.getFullName());
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessages(Long interviewId) {
        return chatRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId).stream()
                .map(m -> new ChatMessageDto(m.getId(), m.getSender().getFullName(), m.getSender().getEmail(), m.getContent(), m.getMessageType(), m.getCreatedAt()))
                .toList();
    }

    @Transactional
    public ChatMessageDto sendMessage(String email, Long interviewId, String content, String messageType) {
        User sender = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        InterviewChatMessage msg = new InterviewChatMessage();
        msg.setInterview(interview);
        msg.setSender(sender);
        msg.setContent(content);
        msg.setMessageType(messageType != null ? messageType : "TEXT");
        msg = chatRepository.save(msg);
        return new ChatMessageDto(msg.getId(), sender.getFullName(), sender.getEmail(), msg.getContent(), msg.getMessageType(), msg.getCreatedAt());
    }

    @Transactional
    public void setRecordingConsent(String email, Long interviewId, boolean consented) {
        User user = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        RecordingConsent rc = consentRepository.findByInterviewIdAndUserId(interviewId, user.getId())
                .orElseGet(() -> {
                    RecordingConsent created = new RecordingConsent();
                    created.setInterview(interview);
                    created.setUser(user);
                    return created;
                });
        rc.setConsented(consented);
        rc.setUpdatedAt(Instant.now());
        consentRepository.save(rc);
    }

    @Transactional
    public RecordingDto startRecording(String email, Long interviewId) {
        User user = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        List<RecordingConsent> consents = consentRepository.findByInterviewId(interviewId);
        if (consents.isEmpty() || consents.stream().anyMatch(c -> !c.isConsented())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "All participants must consent before recording can start");
        }
        InterviewRecording rec = new InterviewRecording();
        rec.setInterview(interview);
        rec.setStartedBy(user);
        rec.setStatus("RECORDING");
        rec.setStorageUrl("s3://hireflow-recordings/interview-" + interviewId + "-" + System.currentTimeMillis() + ".webm");
        rec = recordingRepository.save(rec);
        return new RecordingDto(rec.getId(), interviewId, rec.getStatus(), rec.getStorageUrl(), rec.getStartedAt());
    }

    @Transactional
    public ScorecardDto submitScorecard(String email, Long interviewId, ScorecardRequest req) {
        User interviewer = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        InterviewScorecard sc = new InterviewScorecard();
        sc.setInterview(interview);
        sc.setInterviewer(interviewer);
        sc.setOverallScore(req.overallScore());
        sc.setRecommendation(req.recommendation() != null ? req.recommendation().toUpperCase() : "PROCEED");
        sc.setStrengths(req.strengths());
        sc.setWeaknesses(req.weaknesses());
        sc.setSuggestions(req.suggestions());
        sc.setWrittenFeedback(req.writtenFeedback());
        sc = scorecardRepository.save(sc);
        return new ScorecardDto(sc.getId(), interviewer.getFullName(), sc.getOverallScore(), sc.getRecommendation(), sc.getStrengths(), sc.getWeaknesses(), sc.getSuggestions(), sc.getWrittenFeedback(), sc.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<ScorecardDto> getScorecards(Long interviewId) {
        return scorecardRepository.findByInterviewIdOrderByCreatedAtDesc(interviewId).stream()
                .map(sc -> new ScorecardDto(sc.getId(), sc.getInterviewer().getFullName(), sc.getOverallScore(), sc.getRecommendation(), sc.getStrengths(), sc.getWeaknesses(), sc.getSuggestions(), sc.getWrittenFeedback(), sc.getCreatedAt()))
                .toList();
    }
}
