package com.hyrrapp.modules.calendar.provider;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarProviderRegistryTest {

    @Mock
    private CalendarProviderService googleProvider;

    @Mock
    private CalendarProviderService microsoftProvider;

    private CalendarProviderRegistry registry;

    @BeforeEach
    void setUp() {
        when(googleProvider.getProviderType()).thenReturn(CalendarProvider.GOOGLE);
        when(microsoftProvider.getProviderType()).thenReturn(CalendarProvider.MICROSOFT);

        registry = new CalendarProviderRegistry(List.of(googleProvider, microsoftProvider));
    }

    @Test
    @DisplayName("CalendarProviderRegistry: should return Google provider when requested")
    void testGetGoogleProvider() {
        CalendarProviderService service = registry.getProvider(CalendarProvider.GOOGLE);
        assertThat(service).isEqualTo(googleProvider);
    }

    @Test
    @DisplayName("CalendarProviderRegistry: should return Microsoft provider when requested")
    void testGetMicrosoftProvider() {
        CalendarProviderService service = registry.getProvider(CalendarProvider.MICROSOFT);
        assertThat(service).isEqualTo(microsoftProvider);
    }

    @Test
    @DisplayName("CalendarProviderRegistry: should throw BadRequestException when provider is null")
    void testGetNullProviderThrows() {
        assertThatThrownBy(() -> registry.getProvider(null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must not be null");
    }
}
