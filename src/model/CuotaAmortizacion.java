package model;

/**
 * Representa una cuota dentro de un cronograma de amortización de deuda (método francés o alemán).
 */
public class CuotaAmortizacion {
    private int numeroCuota;
    private double cuotaTotal;
    private double amortizacionCapital;
    private double interes;
    private double saldoRestante;

    public CuotaAmortizacion() {
    }

    public CuotaAmortizacion(int numeroCuota, double cuotaTotal, double amortizacionCapital, double interes, double saldoRestante) {
        this.numeroCuota = numeroCuota;
        this.cuotaTotal = cuotaTotal;
        this.amortizacionCapital = amortizacionCapital;
        this.interes = interes;
        this.saldoRestante = saldoRestante;
    }

    public int getNumeroCuota() {
        return numeroCuota;
    }

    public void setNumeroCuota(int numeroCuota) {
        this.numeroCuota = numeroCuota;
    }

    public double getCuotaTotal() {
        return cuotaTotal;
    }

    public void setCuotaTotal(double cuotaTotal) {
        this.cuotaTotal = cuotaTotal;
    }

    public double getAmortizacionCapital() {
        return amortizacionCapital;
    }

    public void setAmortizacionCapital(double amortizacionCapital) {
        this.amortizacionCapital = amortizacionCapital;
    }

    public double getInteres() {
        return interes;
    }

    public void setInteres(double interes) {
        this.interes = interes;
    }

    public double getSaldoRestante() {
        return saldoRestante;
    }

    public void setSaldoRestante(double saldoRestante) {
        this.saldoRestante = saldoRestante;
    }
}
