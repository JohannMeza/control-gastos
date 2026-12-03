package controller;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import model.ComboItem;
import model.DashboardGraficos;
import model.DashboardResumen;
import model.PagoProgramado;
import model.Presupuesto;
import model.PresupuestoActividad;
import model.Session;
import model.Usuario;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import service.IDashboardService;
import service.IPresupuestoService;
import view.PresupuestoView;

import static org.junit.Assert.*;

public class PresupuestoControllerTest {

    private Usuario usuarioPrueba;

    @Before
    public void setUp() {
        org.junit.Assume.assumeTrue(!java.awt.GraphicsEnvironment.isHeadless());
        usuarioPrueba = new Usuario();
        usuarioPrueba.setId(2011);
        usuarioPrueba.setNombre("Johann");
        usuarioPrueba.setRol("ADMIN");
        Session.getInstance().setUsuarioActivo(usuarioPrueba);
    }

    @After
    public void tearDown() {
        Session.getInstance().setUsuarioActivo(null);
    }

    @Test
    public void testInicializacionTarjetasPresupuesto() {
        Presupuesto p1 = new Presupuesto();
        p1.setIdPresupuesto(1);
        p1.setCategoria("Alimentación");
        p1.setMontoAsignado(800.00);
        p1.setMontoGastado(750.00);
        p1.setEstadoPresupuesto("En camino");
        p1.setProgresoPresupuesto("94");

        Presupuesto p2 = new Presupuesto();
        p2.setIdPresupuesto(2);
        p2.setCategoria("Transporte");
        p2.setMontoAsignado(565.00);
        p2.setMontoGastado(554.90);
        p2.setEstadoPresupuesto("En camino");
        p2.setProgresoPresupuesto("98");

        MockPresupuestoService mockPresupuesto = new MockPresupuestoService(Arrays.asList(p1, p2));
        MockDashboardService mockDashboard = new MockDashboardService(1200.00);

        PresupuestoView view = new PresupuestoView(false);
        new PresupuestoController(view, mockPresupuesto, mockDashboard);

        assertEquals("MARGEN DISPONIBLE", view.jLabel33.getText());
        assertEquals("S/. " + String.format("%.2f", 1365.00), view.jLabel21.getText());
        assertEquals("S/. " + String.format("%.2f", 1200.00), view.lblIngresoVal.getText());
        assertEquals("S/. " + String.format("%.2f", 1304.90), view.jLabel23.getText());
        assertEquals("-S/. " + String.format("%.2f", 165.00), view.jLabel34.getText());
        assertEquals("FUERA DEL PRESUPUESTO", view.jLabel36.getText());
        assertEquals(new Color(217, 119, 6), view.jLabel34.getForeground());
        assertEquals(new Color(217, 119, 6), view.jLabel36.getForeground());
    }

    @Test
    public void testAlternanciaBotonAgregarActualizarPresupuesto() {
        Presupuesto p1 = new Presupuesto();
        p1.setIdPresupuesto(10);
        p1.setCategoria("Alimentación");
        p1.setMontoAsignado(500.00);
        p1.setMontoGastado(120.00);
        p1.setEstadoPresupuesto("En camino");
        p1.setProgresoPresupuesto("24");

        MockPresupuestoService mockPresupuesto = new MockPresupuestoService(Collections.singletonList(p1));
        MockDashboardService mockDashboard = new MockDashboardService(2000.00);

        PresupuestoView view = new PresupuestoView(false);
        new PresupuestoController(view, mockPresupuesto, mockDashboard);

        assertEquals("Agregar Presupuesto", view.btnAgregarEditarPresupuesto.getText());
        assertEquals("NUEVO PRESUPUESTO", view.lblRegistro.getText());
        assertEquals(0, view.idPresupuestoSeleccionado);
        assertEquals("DENTRO DEL PRESUPUESTO", view.jLabel36.getText());

        assertTrue(view.tblPresupuestos.getRowCount() > 0);
        view.tblPresupuestos.setRowSelectionInterval(0, 0);
        for (java.awt.event.MouseListener ml : view.tblPresupuestos.getMouseListeners()) {
            ml.mouseClicked(new java.awt.event.MouseEvent(view.tblPresupuestos, 0, 0, 0, 0, 0, 1, false));
        }
        assertEquals("Actualizar Presupuesto", view.btnAgregarEditarPresupuesto.getText());
        assertEquals("EDITAR PRESUPUESTO", view.lblRegistro.getText());
        assertEquals(10, view.idPresupuestoSeleccionado);

        view.limpiarFormularioGasto();
        assertEquals("Agregar Presupuesto", view.btnAgregarEditarPresupuesto.getText());
        assertEquals("NUEVO PRESUPUESTO", view.lblRegistro.getText());
        assertEquals(0, view.idPresupuestoSeleccionado);
    }

    private static class MockPresupuestoService implements IPresupuestoService {
        private final List<Presupuesto> presupuestos;

        MockPresupuestoService(List<Presupuesto> presupuestos) {
            this.presupuestos = presupuestos;
        }

        @Override
        public List<ComboItem> listarCategorias() {
            return Arrays.asList(new ComboItem(1, "Alimentación"), new ComboItem(2, "Transporte"));
        }

        @Override
        public List<ComboItem> listarPeriodo() {
            return Collections.singletonList(new ComboItem(1, "Mensual"));
        }

        @Override
        public List<Presupuesto> listarPresupuesto(int idUsuario, int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin, int idCategoria, int idEstado) {
            return presupuestos;
        }

        @Override
        public List<PresupuestoActividad> listarPresupuestoActividades(int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin) {
            return Collections.emptyList();
        }

        @Override
        public String guardarPresupuesto(Presupuesto presupuesto) { return "OK"; }

        @Override
        public String actualizarPresupuesto(Presupuesto presupuesto) { return "OK"; }

        @Override
        public String eliminarPresupuesto(int idPresupuesto) { return "OK"; }

        @Override
        public List<Integer> obtenerAniosConDatos(int idUsuario) { return Collections.singletonList(2026); }

        @Override
        public double[] calcularDistribucion503020(double ingresoTotal) { return new double[]{0, 0, 0}; }

        @Override
        public double calcularPorcentajeEjecucion(double montoAsignado, double montoGastado) { return 0; }

        @Override
        public double calcularSaldoDisponible(double montoAsignado, double montoGastado) { return 0; }

        @Override
        public String evaluarAlertaPresupuesto(double porcentajeEjecucion) { return "NORMAL"; }
    }

    private static class MockDashboardService implements IDashboardService {
        private final double ingresosMes;

        MockDashboardService(double ingresosMes) {
            this.ingresosMes = ingresosMes;
        }

        @Override
        public DashboardResumen obtenerResumen(int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin, int idCategoria, int idTipoGasto, double montoMin, double montoMax) {
            DashboardResumen r = new DashboardResumen();
            r.setIngresosMes(ingresosMes);
            return r;
        }

        @Override
        public List<DashboardGraficos> obtenerGraficos(int idUsuarioOwner, int idFiltradoUsuario, String fechaInicio, String fechaFin, int idCategoria, int idTipoGasto, double montoMin, double montoMax) {
            return Collections.emptyList();
        }

        @Override
        public List<PagoProgramado> obtenerProximosPagos(int idUsuarioOwner) {
            return Collections.emptyList();
        }
    }
}
