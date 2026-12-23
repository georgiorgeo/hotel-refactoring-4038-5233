package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDate;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReportController.class)
public class ReportControllerTest {
    
    @Autowired
    MockMvc mvc;
    
    @MockBean
    ReportService reportService;

    LocalDate from = LocalDate.of(2027, 3, 1);
    LocalDate to = LocalDate.of(2027, 3, 4);

    @Test
    void reportPassesEveryValueToServiceAndReturnsCsvFile() throws Exception {
        when(reportService.managementReport(from, to, true, false, "CSV")).thenReturn ("csv data");
        mvc.perform(get("/reports/export")
                        .param("from", "2027-03-01")
                        .param("to", "2027-03-04")
                        .param("includeCancelled", "true")
                        .param("details", "false")
                        .param("format", "CSV"))
                .andExpect(header().string("Content-Disposition","attachment;filename=hotel-report.csv"))
                .andExpect(content().string("csv data"));

    }

    @Test
    void reportUsesDefaultsForMissingOptionalValues() throws Exception {
        when(reportService.managementReport(from, to, false, true, "TEXT")).thenReturn ("text data");
        mvc.perform(get("/reports/export")
                        .param("from", "2027-03-01")
                        .param("to", "2027-03-04"))
                .andExpect(header().string("Content-Disposition","attachment;filename=hotel-report.txt"))
                .andExpect(content().string("text data"));
    }
}
