package itch.tspw.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Datos de una gráfica de barras horizontales (una o dos series) que se dibuja
 * igual en pantalla (HTML/CSS) y en el PDF del reporte, sin librerías externas.
 */
public class Grafica {

    public static class Barra {
        private final String etiqueta;
        private final double[] valores;
        private double maximo = 1;

        public Barra(String etiqueta, double... valores) {
            this.etiqueta = etiqueta;
            this.valores = valores;
        }
        public String getEtiqueta() { return etiqueta; }
        public double[] getValores() { return valores; }
        public double getMaximo() { return maximo; }

        // Valor como texto (sin decimales si es entero)
        public String texto(int serie) {
            double v = valores[serie];
            return v == Math.floor(v) ? String.valueOf((long) v) : String.format("%.1f", v);
        }
        // Ancho de la barra en % respecto al mayor valor de la gráfica
        public double ancho(int serie) {
            return maximo <= 0 ? 0 : Math.max(0, valores[serie]) * 100.0 / maximo;
        }
    }

    private final String titulo;
    private final List<String> series;
    private final List<Barra> barras = new ArrayList<>();
    private String unidad = "";

    public Grafica(String titulo, String... series) {
        this.titulo = titulo;
        this.series = List.of(series);
    }

    public Grafica agregar(String etiqueta, double... valores) {
        barras.add(new Barra(etiqueta, valores));
        double max = barras.stream().flatMapToDouble(b -> java.util.Arrays.stream(b.valores)).max().orElse(1);
        barras.forEach(b -> b.maximo = max);
        return this;
    }

    public Grafica unidad(String unidad) {
        this.unidad = unidad;
        return this;
    }

    public String getTitulo() { return titulo; }
    public List<String> getSeries() { return series; }
    public List<Barra> getBarras() { return barras; }
    public String getUnidad() { return unidad; }
    public boolean isVacia() { return barras.isEmpty(); }
}
