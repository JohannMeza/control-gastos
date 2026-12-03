package service;

import dao.DeudaDAO;
import dao.IDeudaDAO;
import java.util.ArrayList;
import java.util.List;
import model.ComboItem;
import model.CuotaAmortizacion;
import model.Deuda;
import model.AbonoDeuda;
import model.DeudaResumen;

public class DeudaService implements IDeudaService {
    private final IDeudaDAO dao;

    public DeudaService() {
        this(new DeudaDAO());
    }

    public DeudaService(IDeudaDAO dao) {
        this.dao = dao;
    }

    public List<ComboItem> listarDeudasCombo(int idUsuario) {
        return dao.listarDeudasCombo(idUsuario);
    }

    public List<Deuda> listarDeudas(int idUsuario) {
        return dao.listarDeudas(idUsuario);
    }

    public Deuda obtenerPorId(int idDeuda) {
        return dao.obtenerPorId(idDeuda);
    }

    public String guardar(Deuda deuda) {
        return dao.guardar(deuda);
    }

    public String actualizar(Deuda deuda) {
        return dao.actualizar(deuda);
    }

    public String eliminar(int idDeuda) {
        return dao.eliminar(idDeuda);
    }

    public String registrarAbono(AbonoDeuda abono) {
        return dao.registrarAbono(abono);
    }

    public DeudaResumen obtenerResumen(int idUsuario) {
        return dao.obtenerResumen(idUsuario);
    }

    public List<AbonoDeuda> listarHistorialAbonos(int idUsuario) {
        return dao.listarHistorialAbonos(idUsuario);
    }

    public double obtenerUltimoAbono(int idDeuda) {
        return dao.obtenerUltimoAbono(idDeuda);
    }

    public double calcularSaldoPendiente(double montoTotal, double montoPagado) {
        if (montoTotal <= 0 || Double.isNaN(montoTotal) || Double.isInfinite(montoTotal)) {
            throw new IllegalArgumentException("El monto total de la deuda debe ser mayor a cero.");
        }
        if (montoPagado < 0 || Double.isNaN(montoPagado) || Double.isInfinite(montoPagado)) {
            throw new IllegalArgumentException("El monto pagado no puede ser negativo.");
        }
        return Math.max(0.0, Math.round((montoTotal - montoPagado) * 100.0) / 100.0);
    }

    public double calcularPorcentajeAmortizacion(double montoTotal, double montoPagado) {
        if (montoTotal <= 0 || Double.isNaN(montoTotal) || Double.isInfinite(montoTotal)) {
            throw new IllegalArgumentException("El monto total de la deuda debe ser mayor a cero.");
        }
        if (montoPagado < 0 || Double.isNaN(montoPagado) || Double.isInfinite(montoPagado)) {
            throw new IllegalArgumentException("El monto pagado no puede ser negativo.");
        }
        double porcentaje = (montoPagado / montoTotal) * 100.0;
        return Math.min(100.0, Math.round(porcentaje * 100.0) / 100.0);
    }

    public void validarAbono(AbonoDeuda abono, double saldoPendiente) {
        if (abono == null) {
            throw new IllegalArgumentException("El abono no puede ser nulo.");
        }
        if (abono.getMontoAbono() <= 0 || Double.isNaN(abono.getMontoAbono()) || Double.isInfinite(abono.getMontoAbono())) {
            throw new IllegalArgumentException("El monto del abono debe ser mayor a cero.");
        }
        if (abono.getMontoAbono() > saldoPendiente) {
            throw new IllegalArgumentException("El monto del abono no puede exceder el saldo pendiente.");
        }
    }

    @Override
    public List<CuotaAmortizacion> calcularCronogramaFrances(double montoPrincipal, double teaPorcentaje, int plazoMeses) {
        validarParametrosCronograma(montoPrincipal, teaPorcentaje, plazoMeses);
        double tem = calcularTasaMensualDesdeTea(teaPorcentaje);
        double cuotaFija = (tem == 0.0)
            ? redondear2(montoPrincipal / plazoMeses)
            : redondear2(montoPrincipal * (tem / (1.0 - Math.pow(1.0 + tem, -plazoMeses))));

        List<CuotaAmortizacion> cronograma = new ArrayList<>(plazoMeses);
        double saldo = redondear2(montoPrincipal);
        for (int k = 1; k <= plazoMeses; k++) {
            double interes = redondear2(saldo * tem);
            double capital;
            double cuota;
            if (k < plazoMeses) {
                capital = redondear2(cuotaFija - interes);
                cuota = cuotaFija;
                saldo = redondear2(saldo - capital);
            } else {
                capital = saldo;
                cuota = redondear2(capital + interes);
                saldo = 0.0;
            }
            cronograma.add(new CuotaAmortizacion(k, cuota, capital, interes, saldo));
        }
        return cronograma;
    }

    @Override
    public List<CuotaAmortizacion> calcularCronogramaAleman(double montoPrincipal, double teaPorcentaje, int plazoMeses) {
        validarParametrosCronograma(montoPrincipal, teaPorcentaje, plazoMeses);
        double tem = calcularTasaMensualDesdeTea(teaPorcentaje);
        double capitalFijo = redondear2(montoPrincipal / plazoMeses);

        List<CuotaAmortizacion> cronograma = new ArrayList<>(plazoMeses);
        double saldo = redondear2(montoPrincipal);
        for (int k = 1; k <= plazoMeses; k++) {
            double interes = redondear2(saldo * tem);
            double capital = (k < plazoMeses) ? capitalFijo : saldo;
            double cuota = redondear2(capital + interes);
            saldo = (k < plazoMeses) ? redondear2(saldo - capital) : 0.0;
            cronograma.add(new CuotaAmortizacion(k, cuota, capital, interes, saldo));
        }
        return cronograma;
    }

    private void validarParametrosCronograma(double montoPrincipal, double teaPorcentaje, int plazoMeses) {
        if (montoPrincipal <= 0 || Double.isNaN(montoPrincipal) || Double.isInfinite(montoPrincipal)) {
            throw new IllegalArgumentException("El monto principal debe ser mayor a cero.");
        }
        if (teaPorcentaje < 0 || Double.isNaN(teaPorcentaje) || Double.isInfinite(teaPorcentaje)) {
            throw new IllegalArgumentException("La TEA no puede ser negativa.");
        }
        if (plazoMeses <= 0) {
            throw new IllegalArgumentException("El plazo en meses debe ser mayor a cero.");
        }
    }

    private double calcularTasaMensualDesdeTea(double teaPorcentaje) {
        if (teaPorcentaje == 0.0) {
            return 0.0;
        }
        return Math.pow(1.0 + (teaPorcentaje / 100.0), 1.0 / 12.0) - 1.0;
    }

    private double redondear2(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }
}
