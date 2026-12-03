package service;

import dao.IDashboardDAO;
import java.util.Collections;
import java.util.List;
import model.DashboardGraficos;
import model.DashboardResumen;
import model.PagoProgramado;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

public class DashboardServiceTest {

    private DashboardService service;

    @Before
    public void setUp() {
        service = new DashboardService(new MockDashboardDAO());
    }

    @Test
    public void testObtenerResumenConsolidaMetricas() {
        DashboardResumen r = service.obtenerResumen(1, 0, "2026-11-01", "2026-11-30", 0, 0, 0, 99999);
        assertNotNull(r);
        assertEquals(3500.0, r.getIngresosMes(), 0.001);
        assertEquals(1200.0, r.getGastosMes(), 0.001);
        assertEquals(2300.0, r.getBalanceMes(), 0.001);
    }

    @Test
    public void testObtenerGraficosYProximosPagos() {
        List<DashboardGraficos> graficos = service.obtenerGraficos(1, 0, "2026-11-01", "2026-11-30", 0, 0, 0, 99999);
        assertEquals(1, graficos.size());
        assertEquals("Alimentación", graficos.get(0).getCategoria());

        List<PagoProgramado> pagos = service.obtenerProximosPagos(1);
        assertEquals(1, pagos.size());
        assertEquals("Préstamo UTP", pagos.get(0).getConcepto());
    }

    private static class MockDashboardDAO implements IDashboardDAO {
        @Override
        public DashboardResumen obtenerResumen(int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin, int idCategoria, int idTipoGasto, double montoMin, double montoMax) {
            DashboardResumen r = new DashboardResumen();
            r.setIngresosMes(3500.0);
            r.setGastosMes(1200.0);
            r.setAhorrosMes(500.0);
            r.setBalanceMes(2300.0);
            return r;
        }

        @Override
        public List<DashboardGraficos> obtenerGraficos(int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin, int idCategoria, int idTipoGasto, double montoMin, double montoMax) {
            DashboardGraficos g = new DashboardGraficos();
            g.setCategoria("Alimentación");
            g.setLimite(1000.0);
            g.setGasto(780.0);
            return Collections.singletonList(g);
        }

        @Override
        public List<PagoProgramado> obtenerProximosPagos(int idUsuarioOwner) {
            PagoProgramado p = new PagoProgramado();
            p.setConcepto("Préstamo UTP");
            p.setMonto(450.0);
            p.setFechaVencimiento("30/11/2026");
            return Collections.singletonList(p);
        }
    }
}
