package com.hyrrapp.modules.support.notes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.notes.controller.SupportInternalNoteController;
import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.dto.InternalNotesSummaryDto;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("SupportInternalNoteController Integration Tests")
class SupportInternalNoteControllerTest {

    private MockMvc mockMvc;
    private SupportInternalNoteService noteService;
    private ObjectMapper objectMapper;
    private UsernamePasswordAuthenticationToken auth;

    @BeforeEach
    void setUp() {
        noteService = Mockito.mock(SupportInternalNoteService.class);
        objectMapper = new ObjectMapper();

        mockMvc = MockMvcBuilders.standaloneSetup(new SupportInternalNoteController(noteService)).build();

        auth = new UsernamePasswordAuthenticationToken(
                "agent@hyrrapp.com", "n/a", List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/internal-notes returns notes for authorized agent")
    void testGetInternalNotes() throws Exception {
        InternalNoteDto note = InternalNoteDto.builder()
                .id(1L)
                .noteId("INOTE-001")
                .ticketReference("HIRR-TEST-001")
                .authorUserId(101L)
                .authorName("Sarah Agent")
                .content("Internal triage note")
                .noteType("NOTE")
                .visibility("INTERNAL_ONLY")
                .createdAt(Instant.now())
                .build();

        when(noteService.getInternalNotes(eq("HIRR-TEST-001"), anyLong(), anyString(), eq(true), any()))
                .thenReturn(List.of(note));

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-TEST-001/internal-notes").principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].noteId").value("INOTE-001"))
                .andExpect(jsonPath("$[0].content").value("Internal triage note"))
                .andExpect(jsonPath("$[0].visibility").value("INTERNAL_ONLY"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ref}/internal-notes creates note and returns HTTP 201")
    void testCreateInternalNote() throws Exception {
        CreateInternalNoteRequest request = CreateInternalNoteRequest.builder()
                .content("Investigating payment gateway webhook latency.")
                .build();

        InternalNoteDto created = InternalNoteDto.builder()
                .id(2L)
                .noteId("INOTE-002")
                .ticketReference("HIRR-TEST-001")
                .authorUserId(101L)
                .authorName("Sarah Agent")
                .content("Investigating payment gateway webhook latency.")
                .noteType("NOTE")
                .visibility("INTERNAL_ONLY")
                .createdAt(Instant.now())
                .build();

        when(noteService.createInternalNote(
                eq("HIRR-TEST-001"), any(CreateInternalNoteRequest.class), anyLong(), anyString(), anyString(), anyString(), any()))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-TEST-001/internal-notes")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noteId").value("INOTE-002"))
                .andExpect(jsonPath("$.content").value("Investigating payment gateway webhook latency."))
                .andExpect(jsonPath("$.visibility").value("INTERNAL_ONLY"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ref}/internal-notes/{noteId}/replies adds reply to note")
    void testReplyToInternalNote() throws Exception {
        CreateInternalNoteRequest request = CreateInternalNoteRequest.builder()
                .content("Logs show Redis connection pool exhausted.")
                .build();

        InternalNoteDto reply = InternalNoteDto.builder()
                .id(3L)
                .noteId("INOTE-003")
                .ticketReference("HIRR-TEST-001")
                .authorUserId(102L)
                .authorName("Alex Tier2")
                .content("Logs show Redis connection pool exhausted.")
                .noteType("DISCUSSION_REPLY")
                .parentNoteId(2L)
                .visibility("INTERNAL_ONLY")
                .createdAt(Instant.now())
                .build();

        when(noteService.replyToInternalNote(
                eq("HIRR-TEST-001"), eq(2L), any(CreateInternalNoteRequest.class), anyLong(), anyString(), anyString(), anyString(), any()))
                .thenReturn(reply);

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-TEST-001/internal-notes/2/replies")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noteId").value("INOTE-003"))
                .andExpect(jsonPath("$.parentNoteId").value(2))
                .andExpect(jsonPath("$.noteType").value("DISCUSSION_REPLY"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/internal-notes/summary returns summary stats")
    void testGetInternalNotesSummary() throws Exception {
        InternalNotesSummaryDto summary = InternalNotesSummaryDto.builder()
                .ticketReference("HIRR-TEST-001")
                .totalNotes(3)
                .totalReplies(2)
                .notes(Collections.emptyList())
                .build();

        when(noteService.getInternalNotesSummary(eq("HIRR-TEST-001"), anyLong(), anyString(), eq(true), any()))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-TEST-001/internal-notes/summary").principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketReference").value("HIRR-TEST-001"))
                .andExpect(jsonPath("$.totalNotes").value(3))
                .andExpect(jsonPath("$.totalReplies").value(2));
    }

    @Test
    @DisplayName("Non-existent ticket returns HTTP 404")
    void testGetInternalNotesNotFound() throws Exception {
        when(noteService.getInternalNotes(eq("HIRR-NOTFOUND"), anyLong(), anyString(), eq(true), any()))
                .thenThrow(new ResourceNotFoundException("Support ticket not found: HIRR-NOTFOUND"));

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-NOTFOUND/internal-notes").principal(auth))
                .andExpect(status().isNotFound());
    }
}

