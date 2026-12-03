package util;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.table.DefaultTableModel;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;

import static org.junit.Assert.*;

public class ExportUtilTest {

    @Test
    public void testExportarTablaCsvYExcelGeneraArchivosValidos() throws Exception {
        DefaultTableModel model = new DefaultTableModel(
            new Object[] { "Fecha", "Descripción", "Monto", "Acciones" },
            0
        );
        model.addRow(new Object[] { "25/11/2026", "Supermercado", "S/. 250.50", "Editar" });
        model.addRow(new Object[] { "26/11/2026", "Sueldo", 3500.00, "Eliminar" });

        Path csvPath = Files.createTempFile("finandes-export-", ".csv");
        Path xlsxPath = Files.createTempFile("finandes-export-", ".xlsx");
        try {
            File csvFile = csvPath.toFile();
            ExportUtil.exportarTablaCSVArchivo(model, csvFile);
            assertTrue(csvFile.length() > 0);
            String csvContent = new String(Files.readAllBytes(csvPath), StandardCharsets.UTF_8);
            assertTrue(csvContent.contains("Supermercado"));
            assertFalse("La columna Acciones debe excluirse", csvContent.contains("Acciones"));

            File xlsxFile = xlsxPath.toFile();
            ExportUtil.exportarTablaExcelArchivo(model, "Reporte Test", xlsxFile);
            assertTrue(xlsxFile.length() > 0);
            try (FileInputStream fis = new FileInputStream(xlsxFile);
                 XSSFWorkbook wb = new XSSFWorkbook(fis)) {
                assertEquals("Reporte Test", wb.getSheetAt(0).getSheetName());
                assertEquals("Supermercado", wb.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
                assertEquals(250.50, wb.getSheetAt(0).getRow(1).getCell(2).getNumericCellValue(), 0.001);
            }
        } finally {
            Files.deleteIfExists(csvPath);
            Files.deleteIfExists(xlsxPath);
        }
    }
}
