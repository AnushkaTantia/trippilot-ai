package com.trippilot.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TravelGuidesTest {

    @Test
    void everySectionBecomesAPassageThatNamesItsGuide() {
        assertThat(TravelGuides.passages()).hasSizeGreaterThan(20).allSatisfy(passage ->
                assertThat(passage.getText()).startsWith(passage.getMetadata().get("guide") + ": "));
    }
}
