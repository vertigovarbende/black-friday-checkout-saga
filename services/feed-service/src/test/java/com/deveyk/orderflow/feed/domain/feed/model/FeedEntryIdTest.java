package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedEntryIdTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidIds")
    @DisplayName("Stream id biçiminde olmayan değer FeedEntryId olamaz")
    void givenInvalidValue_whenCreate_thenDomainValidationException(final String value) {
        // When / Then
        assertThat(FeedEntryId.isValid(value)).isFalse();
        assertThatThrownBy(() -> new FeedEntryId(value))
                .isInstanceOfSatisfying(DomainValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(FeedErrorCode.ENTRY_ID_INVALID));
    }

    @Test
    @DisplayName("Stream id'leri önce zamana, sonra sıraya göre karşılaştırılır")
    void givenEntryIds_whenIsAfter_thenComparedByTimeThenSequence() {
        // Given
        final FeedEntryId first = new FeedEntryId("1700000000000-1");
        final FeedEntryId sameTimeLater = new FeedEntryId("1700000000000-2");
        final FeedEntryId laterTime = new FeedEntryId("1700000000001-0");

        // When / Then
        assertThat(sameTimeLater.isAfter(first)).isTrue();
        assertThat(laterTime.isAfter(sameTimeLater)).isTrue();
        assertThat(first.isAfter(laterTime)).isFalse();
        assertThat(first.isAfter(first)).isFalse();
    }

    @Test
    @DisplayName("Karşılaştırma metin değil sayı sırasıyladır: 10-0, 9-0'dan sonradır")
    void givenDifferentDigitCounts_whenIsAfter_thenNumericOrder() {
        // Given
        final FeedEntryId nine = new FeedEntryId("9-0");
        final FeedEntryId ten = new FeedEntryId("10-0");

        // When / Then
        assertThat(ten.isAfter(nine)).isTrue();
    }

    private static Stream<Arguments> invalidIds() {
        return Stream.of(
                Arguments.of(Named.of("sıra yok", "1700000000000")),
                Arguments.of(Named.of("harf", "abc-0")),
                Arguments.of(Named.of("Redis'in özel id'si", "$")),
                Arguments.of(Named.of("64 bit'ten büyük", "99999999999999999999-0"))
        );
    }
}
