package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.FilaF52;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;

/**
 * Llena la plantilla JasperReports del formulario F5.2 ({@value #PLANTILLA}) con las filas de un periodo
 * y la exporta a Excel (.xlsx). La plantilla se compila una sola vez, al primer uso. Las opciones del
 * Excel (nombre de la hoja, tipos de celda, fila inmovilizada) van como propiedades en la plantilla.
 */
@Component
public class GeneradorExcelSireci {

    static final String PLANTILLA = "reportes/sireci-f52.jrxml";

    private volatile JasperReport reporte;

    public byte[] generar(List<FilaF52> filas) {
        try {
            JasperPrint impreso = JasperFillManager.fillReport(plantilla(), new HashMap<>(),
                    new JRBeanCollectionDataSource(filas));
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            JRXlsxExporter exportador = new JRXlsxExporter();
            exportador.setExporterInput(new SimpleExporterInput(impreso));
            exportador.setExporterOutput(new SimpleOutputStreamExporterOutput(salida));
            exportador.exportReport();
            return salida.toByteArray();
        } catch (JRException e) {
            throw new IllegalStateException("No se pudo generar el Excel del reporte SIRECI: " + e.getMessage(), e);
        }
    }

    private JasperReport plantilla() throws JRException {
        JasperReport compilado = reporte;
        if (compilado == null) {
            synchronized (this) {
                compilado = reporte;
                if (compilado == null) {
                    try (InputStream jrxml = new ClassPathResource(PLANTILLA).getInputStream()) {
                        compilado = JasperCompileManager.compileReport(jrxml);
                    } catch (IOException e) {
                        throw new JRException("No se encontró la plantilla " + PLANTILLA, e);
                    }
                    reporte = compilado;
                }
            }
        }
        return compilado;
    }
}
