package com.ledgerlens.transactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PaySimCsvParserTest {

    private static final String HEADER =
            "step,type,amount,nameOrig,oldbalanceOrg,newbalanceOrig,nameDest,oldbalanceDest,newbalanceDest,isFraud,isFlaggedFraud\n";

    @Test
    void parsesPaySimRows() throws Exception {
        var rows = PaySimCsvParser.parse(new StringReader(HEADER
                + "1,TRANSFER,181.0,C1305486145,181.0,0.0,C553264065,0.0,0.0,1,0\n"
                + "1,PAYMENT,9839.64,C1231006815,170136.0,160296.36,M1979787155,0.0,0.0,0,0\n"), 10);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).type()).isEqualTo("TRANSFER");
        assertThat(rows.get(0).isFraud()).isTrue();
        assertThat(rows.get(1).amount()).isEqualByComparingTo(new BigDecimal("9839.64"));
    }

    @Test
    void rejectsMissingColumns() {
        assertThatThrownBy(() -> PaySimCsvParser.parse(new StringReader("step,type,amount\n1,PAYMENT,5\n"), 10))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nameOrig");
    }

    @Test
    void reportsBadLineNumber() {
        assertThatThrownBy(() -> PaySimCsvParser.parse(new StringReader(HEADER
                + "1,WIRE,1,a,1,0,b,0,0,0,0\n"), 10))
                .hasMessageContaining("Line 2").hasMessageContaining("WIRE");
    }

    @Test
    void enforcesRowLimit() {
        String row = "1,PAYMENT,1,a,10,9,b,0,0,0,0\n";
        assertThatThrownBy(() -> PaySimCsvParser.parse(new StringReader(HEADER + row + row + row), 2))
                .hasMessageContaining("limit");
    }
}
