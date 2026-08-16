package com.rental.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import com.rental.ai.domain.Intent;
import com.rental.ai.domain.Interpretation;
import com.rental.ai.domain.Interpretation.Recognized;
import com.rental.metering.domain.MeterType;

class DeterministicNaturalLanguageInterpreterTest {

    private final DeterministicNaturalLanguageInterpreter interpreter =
            new DeterministicNaturalLanguageInterpreter();

    @Test
    void recognizesDebtQuestionWithRoomId() {
        Interpretation result = interpreter.interpret("Tôi còn nợ tiền phòng 2 tháng này");
        assertThat(result).isInstanceOf(Recognized.class);
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.ROOM_DEBTORS);
        assertThat(recognized.params().roomId()).isEqualTo(2L);
    }

    @Test
    void recognizesConsumptionWithRoomAndMonth() {
        Interpretation result = interpreter.interpret("Tiêu thụ điện phòng 101 trong tháng 2025-03");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.ROOM_CONSUMPTION);
        assertThat(recognized.params().roomId()).isEqualTo(101L);
        assertThat(recognized.params().from()).isEqualTo(YearMonth.of(2025, 3));
        assertThat(recognized.params().meterType()).isEqualTo(MeterType.ELECTRICITY);
    }

    @Test
    void recognizesWaterAnomalyWithRoomId() {
        Interpretation result = interpreter.interpret("Có bất thường tiêu thụ nước phòng 5 không?");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.CONSUMPTION_ANOMALY);
        assertThat(recognized.params().roomId()).isEqualTo(5L);
        assertThat(recognized.params().meterType()).isEqualTo(MeterType.WATER);
    }

    @Test
    void recognizesRevenueWithBuildingId() {
        Interpretation result = interpreter.interpret("Tòa nhà 1 doanh thu tháng 2025-03");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.BUILDING_REVENUE);
        assertThat(recognized.params().buildingId()).isEqualTo(1L);
        assertThat(recognized.params().from()).isEqualTo(YearMonth.of(2025, 3));
    }

    @Test
    void recognizesOccupancy() {
        Interpretation result = interpreter.interpret("Tỷ lệ lấp đầy tòa nhà 2");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.OCCUPANCY);
        assertThat(recognized.params().buildingId()).isEqualTo(2L);
    }

    @Test
    void recognizesEnglishConsumption() {
        Interpretation result = interpreter.interpret("How much did room 7 consume for electricity in 2025-03?");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.ROOM_CONSUMPTION);
        assertThat(recognized.params().roomId()).isEqualTo(7L);
        assertThat(recognized.params().meterType()).isEqualTo(MeterType.ELECTRICITY);
    }

    @Test
    void returnsUnsupportedForUnrelatedMessage() {
        Interpretation result = interpreter.interpret("Chào bạn, hôm nay thời tiết thế nào?");
        assertThat(result).isInstanceOf(Interpretation.Unsupported.class);
    }

    @Test
    void returnsUnsupportedForBlankMessage() {
        assertThat(interpreter.interpret("  ")).isInstanceOf(Interpretation.Unsupported.class);
        assertThat(interpreter.interpret(null)).isInstanceOf(Interpretation.Unsupported.class);
    }

    @Test
    void normalizesDiacritics() {
        assertThat(DeterministicNaturalLanguageInterpreter.normalize("Điện nước tòa nhà"))
                .isEqualTo("dien nuoc toa nha");
    }

    @Test
    void anomalyTakesPriorityOverPlainConsumption() {
        Interpretation result = interpreter.interpret("Tiêu thụ điện bất thường phòng 3 tháng 2025-02");
        Recognized recognized = (Recognized) result;
        assertThat(recognized.intent()).isEqualTo(Intent.CONSUMPTION_ANOMALY);
        assertThat(recognized.params().period()).isEqualTo(YearMonth.of(2025, 2));
    }
}