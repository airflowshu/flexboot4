package com.yunlbd.flexboot4.util;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.annotation.ExcelProperty;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExcelExportUtilTest {

    public static class SampleRow {
        @ExcelProperty("名称")
        private String name;

        @ExcelProperty("数量")
        private Integer count;

        public SampleRow() {
        }

        public SampleRow(String name, Integer count) {
            this.name = name;
            this.count = count;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Integer getCount() {
            return count;
        }

        public void setCount(Integer count) {
            this.count = count;
        }
    }

    @Test
    void writeFluxToTempFileAndReadBackShouldWorkWithEasyExcelAndPoi() throws Exception {
        Flux<SampleRow> flux = Flux.just(
                new SampleRow("alpha", 1),
                new SampleRow("beta", 2)
        );

        File file = ExcelExportUtil.writeFluxToTempFile(flux, SampleRow.class, 10);
        try {
            assertThat(file).exists();
            assertThat(file.length()).isGreaterThan(0);

            List<Map<Integer, String>> rows = EasyExcel.read(file).sheet().doReadSync();
            assertThat(rows).hasSize(2);
            assertThat(rows.get(0).get(0)).isEqualTo("alpha");
            assertThat(rows.get(0).get(1)).isEqualTo("1");
            assertThat(rows.get(1).get(0)).isEqualTo("beta");
            assertThat(rows.get(1).get(1)).isEqualTo("2");
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
