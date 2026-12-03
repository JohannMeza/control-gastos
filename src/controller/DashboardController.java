package controller;

import java.awt.Color;
import java.util.List;
import java.util.ArrayList;
import javax.swing.JOptionPane;
import model.Session;
import model.Usuario;
import model.ComboItem;
import model.DashboardResumen;
import model.DashboardGraficos;
import service.DashboardService;
import service.IDashboardService;
import view.DashboardView;
import view.SystemView;
import view.DeudasView;
import util.AppLogger;

public final class DashboardController {
    private DashboardView view;
    private IDashboardService service;

    // Advanced Filter variables
    private int idCategoriaFiltro = 0;
    private int idTipoGastoFiltro = 0;
    private double montoMinFiltro = 0;
    private double montoMaxFiltro = 99999999;
    private List<DashboardGraficos> ultimoGraficoData = new ArrayList<>();

    public DashboardController(DashboardView view) {
        this(view, new DashboardService());
    }

    public DashboardController(DashboardView view, IDashboardService service) {
        this.view = view;
        this.service = service;

        popularColaboradores();
        popularPeriodos();
        cargarDatos();
        setupListeners();
    }

    private void popularPeriodos() {
        try {
            view.cbTimePeriod.removeAllItems();
            
            // 12 meses hacia atrás desde el mes actual
            java.util.Calendar cal = java.util.Calendar.getInstance();
            for (int i = 0; i < 12; i++) {
                String mes = util.DateUtil.MESES[cal.get(java.util.Calendar.MONTH)];
                int year = cal.get(java.util.Calendar.YEAR);
                view.cbTimePeriod.addItem(mes + " " + year);
                cal.add(java.util.Calendar.MONTH, -1);
            }
            
            // Opción Todo el año
            view.cbTimePeriod.addItem("Todo el año");
            
            // Opción Todo el tiempo
            view.cbTimePeriod.addItem("Todo el tiempo");
            
            view.cbTimePeriod.setSelectedIndex(0);
        } catch (Exception e) {
            AppLogger.error("Error al poblar períodos en DashboardController", e);
        }
    }

    private void popularColaboradores() {
        try {
            view.cbCollaborator.removeAllItems();
            view.cbCollaborator.addItem(new model.ComboItem(0, "Todos los usuarios"));

            int idUsuarioOwner = getActiveUserId();

            service.IUsuarioService uService = new service.UsuarioService();
            Usuario owner = uService.obtenerUsuario(idUsuarioOwner);
            if (owner != null) {
                view.cbCollaborator.addItem(new model.ComboItem(owner.getId(), owner.getNombre() + " (Yo)"));
            }

            List<model.UsuarioCompartido> list = uService.listarUsuariosCompartidos(idUsuarioOwner);
            for (model.UsuarioCompartido uc : list) {
                if (uc.getEstado().equalsIgnoreCase("Activo")) {
                    view.cbCollaborator.addItem(new model.ComboItem(uc.getUsuarioInvitadoId(), uc.getNombreInvitado()));
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error al poblar colaboradores en DashboardController", e);
        }
    }

    public void cargarDatos() {
        long startNanos = System.nanoTime();
        try {
            int idUsuarioOwner = getActiveUserId();

            // Get selected collaborator
            int idFiltradoUsuario = 0;
            if (view.cbCollaborator.getSelectedItem() != null) {
                ComboItem itemColab = (ComboItem) view.cbCollaborator.getSelectedItem();
                idFiltradoUsuario = itemColab.getValue();
            }

            // Get selected period
            String selectionPeriod = (view.cbTimePeriod.getSelectedItem() != null) 
                ? view.cbTimePeriod.getSelectedItem().toString() 
                : util.DateUtil.getCurrentPeriodLabel();
            
            String[] range = util.DateUtil.getPeriodDateRange(selectionPeriod);
            String fechaInicio = range[0];
            String fechaFin = range[1];

            // 1. Cargar Resumen (Tarjetas + Insights)
            DashboardResumen r = service.obtenerResumen(
                idUsuarioOwner, idFiltradoUsuario, fechaInicio, fechaFin,
                idCategoriaFiltro, idTipoGastoFiltro, montoMinFiltro, montoMaxFiltro
            );
            
            double inc = r.getIngresosMes();
            double exp = r.getGastosMes();
            double sav = r.getAhorrosMes();
            double bal = r.getBalanceMes();

            view.lblCardIncomeValue.setText(String.format("S/ %,.2f", inc));
            view.lblCardIncomeChange.setText(r.getIngresosCambio() != null && !r.getIngresosCambio().isEmpty() ? r.getIngresosCambio() : "0.0% vs mes anterior");

            view.lblCardExpensesValue.setText(String.format("S/ %,.2f", exp));
            view.lblCardExpensesChange.setText(r.getGastosCambio() != null && !r.getGastosCambio().isEmpty() ? r.getGastosCambio() : "0.0% vs mes anterior");

            view.lblCardSavingsValue.setText(String.format("S/ %,.2f", sav));
            view.lblCardSavingsChange.setText(r.getAhorrosCambio() != null && !r.getAhorrosCambio().isEmpty() ? r.getAhorrosCambio() : "0% de la meta mensual");

            view.lblCardBalanceValue.setText(String.format("S/ %,.2f", bal));
            view.lblCardBalanceChange.setText(r.getBalanceCambio() != null && !r.getBalanceCambio().isEmpty() ? r.getBalanceCambio() : "Todas las cuentas sincronizadas");

            if (r.getBannerTitle() != null && !r.getBannerTitle().isEmpty()) {
                view.lblSavingsBannerTitle.setText(cleanEncoding(r.getBannerTitle()));
            } else {
                view.lblSavingsBannerTitle.setText("Consejo Financiero");
            }
            if (r.getBannerDesc() != null && !r.getBannerDesc().isEmpty()) {
                view.lblSavingsBannerDesc.setText(cleanEncoding(r.getBannerDesc()));
            } else {
                view.lblSavingsBannerDesc.setText("<html>Registra tus presupuestos e ingresos para recibir recomendaciones de ahorro personalizadas.</html>");
            }
            
            // 2. Cargar Próximos Pagos Dinámicamente
            view.pnlPaymentsList.removeAll();
            view.pnlPaymentsList.setLayout(new javax.swing.BoxLayout(view.pnlPaymentsList, javax.swing.BoxLayout.Y_AXIS));
            List<model.PagoProgramado> pagos = service.obtenerProximosPagos(idUsuarioOwner);
            if (pagos == null || pagos.isEmpty()) {
                javax.swing.JLabel lblEmpty = new javax.swing.JLabel("<html><center>No tienes pagos programados pendientes.<br><span style='color:#94a3b8; font-size:10px;'>Ve al módulo Deudas para registrar cuotas</span></center></html>");
                lblEmpty.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));
                lblEmpty.setForeground(new java.awt.Color(148, 163, 184));
                lblEmpty.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
                lblEmpty.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                lblEmpty.setBorder(javax.swing.BorderFactory.createEmptyBorder(25, 10, 25, 10));
                view.pnlPaymentsList.add(lblEmpty);
            } else {
                for (model.PagoProgramado p : pagos) {
                javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(10, 0));
                card.setBackground(new java.awt.Color(248, 250, 252));
                card.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, new java.awt.Color(241, 245, 249)),
                    javax.swing.BorderFactory.createEmptyBorder(8, 10, 8, 10)
                ));
                card.setMaximumSize(new java.awt.Dimension(310, 52));
                card.setPreferredSize(new java.awt.Dimension(310, 52));

                // Left Panel: Title & Date
                javax.swing.JPanel pnlText = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 2));
                pnlText.setBackground(new java.awt.Color(248, 250, 252));

                javax.swing.JLabel lblConcepto = new javax.swing.JLabel(p.getConcepto());
                lblConcepto.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
                lblConcepto.setForeground(new java.awt.Color(15, 23, 42));

                javax.swing.JLabel lblFecha = new javax.swing.JLabel(p.getFechaVencimiento());
                lblFecha.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 11));
                lblFecha.setForeground(new java.awt.Color(100, 116, 139));

                pnlText.add(lblConcepto);
                pnlText.add(lblFecha);

                // Right Label: Amount
                javax.swing.JLabel lblMonto = new javax.swing.JLabel(String.format("S/ %,.2f", p.getMonto()), javax.swing.SwingConstants.RIGHT);
                lblMonto.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
                lblMonto.setForeground(new java.awt.Color(15, 23, 42));

                card.add(pnlText, java.awt.BorderLayout.CENTER);
                card.add(lblMonto, java.awt.BorderLayout.EAST);

                view.pnlPaymentsList.add(card);
                view.pnlPaymentsList.add(javax.swing.Box.createRigidArea(new java.awt.Dimension(0, 4)));
            }
            }
            view.pnlPaymentsList.revalidate();
            view.pnlPaymentsList.repaint();

            // 2. Cargar Gráficos (Presupuesto vs Gastos)
            List<DashboardGraficos> listGraficos = service.obtenerGraficos(
                idUsuarioOwner, idFiltradoUsuario, fechaInicio, fechaFin,
                idCategoriaFiltro, idTipoGastoFiltro, montoMinFiltro, montoMaxFiltro
            );

            // Always hide static labels from the NetBeans designer
            view.lblHousingTitle.setVisible(false);
            view.lblHousingDesc.setVisible(false);
            view.lblHousingValue.setVisible(false);
            view.pbHousing.setVisible(false);
            view.lblHousingStatus.setVisible(false);
            view.lblHousingPercent.setVisible(false);
            
            view.lblFoodTitle.setVisible(false);
            view.lblFoodDesc.setVisible(false);
            view.lblFoodValue.setVisible(false);
            view.pbFood.setVisible(false);
            view.lblFoodStatus.setVisible(false);
            view.lblFoodExcess.setVisible(false);
            
            view.lblTransportTitle.setVisible(false);
            view.lblTransportDesc.setVisible(false);
            view.lblTransportValue.setVisible(false);
            view.pbTransport.setVisible(false);
            view.lblTransportStatus.setVisible(false);
            view.lblTransportPercent.setVisible(false);

            // Find or create scroll container
            javax.swing.JScrollPane scrollPane = null;
            for (java.awt.Component comp : view.pnlBudgetVsSpending.getComponents()) {
                if (comp instanceof javax.swing.JScrollPane) {
                    scrollPane = (javax.swing.JScrollPane) comp;
                    break;
                }
            }
            if (scrollPane == null) {
                scrollPane = new javax.swing.JScrollPane();
                scrollPane.setBorder(null);
                scrollPane.setBackground(Color.WHITE);
                scrollPane.setHorizontalScrollBarPolicy(javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
                scrollPane.setVerticalScrollBarPolicy(javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
                view.pnlBudgetVsSpending.add(scrollPane, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 50, 560, 305));
            }

            if (listGraficos != null && !listGraficos.isEmpty()) {
                listGraficos.sort((g1, g2) -> {
                    int pct1 = (g1.getLimite() > 0) ? (int)((g1.getGasto() * 100) / g1.getLimite()) : 0;
                    int pct2 = (g2.getLimite() > 0) ? (int)((g2.getGasto() * 100) / g2.getLimite()) : 0;
                    boolean exceeded1 = pct1 >= 100;
                    boolean exceeded2 = pct2 >= 100;

                    if (exceeded1 && !exceeded2) {
                        return -1; // Exceeded first
                    } else if (!exceeded1 && exceeded2) {
                        return 1;
                    } else {
                        return Integer.compare(pct2, pct1); // Higher percentage first
                    }
                });
                ultimoGraficoData = listGraficos;

                javax.swing.JPanel containerPanel = new javax.swing.JPanel();
                containerPanel.setBackground(Color.WHITE);
                containerPanel.setLayout(new java.awt.GridLayout(0, 1, 10, 15));
                containerPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 15, 0, 15));

                int count = 0;
                for (DashboardGraficos gItem : listGraficos) {
                    if (count >= 3) break;
                    javax.swing.JPanel card = crearTarjetaGasto(gItem);
                    containerPanel.add(card);
                    count++;
                }

                // Wrap containerPanel in a top-aligned wrapper panel so it doesn't stretch vertically
                javax.swing.JPanel wrapperPanel = new javax.swing.JPanel(new java.awt.BorderLayout());
                wrapperPanel.setBackground(Color.WHITE);
                wrapperPanel.add(containerPanel, java.awt.BorderLayout.NORTH);

                scrollPane.setViewportView(wrapperPanel);
                scrollPane.setVisible(true);
            } else {
                ultimoGraficoData = java.util.Collections.emptyList();
                javax.swing.JPanel emptyPanel = new javax.swing.JPanel(new java.awt.GridBagLayout());
                emptyPanel.setBackground(Color.WHITE);

                javax.swing.JLabel lblEmpty = new javax.swing.JLabel("<html><center><b>No tienes presupuestos configurados para este período.</b><br><span style='color:#94a3b8; font-size:11px;'>Ve al módulo Presupuestos para agregar tus límites mensuales.</span></center></html>");
                lblEmpty.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 13));
                lblEmpty.setForeground(new java.awt.Color(100, 116, 139));
                lblEmpty.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                emptyPanel.add(lblEmpty);

                scrollPane.setViewportView(emptyPanel);
                scrollPane.setVisible(true);
            }
            view.pnlBudgetVsSpending.revalidate();
            view.pnlBudgetVsSpending.repaint();
            AppLogger.metric("DashboardController.cargarDatos", System.nanoTime() - startNanos);

        } catch (Exception e) {
            AppLogger.error("Error al cargar datos del Dashboard", e);
        }
    }

    private void setupListeners() {
        // "+ Agregar Transacción" button click
        view.btnAddTransaction.addActionListener(e -> {
            SystemView viewSystem = new SystemView();
            viewSystem.setVisible(true);
            view.dispose();
        });

        // "Ver Transacciones Programadas" button click (navigates to Deudas)
        view.btnViewScheduled.addActionListener(e -> {
            DeudasView viewDeudas = new DeudasView();
            viewDeudas.setVisible(true);
            view.dispose();
        });

        // "Exportar PDF" button click
        view.btnExportPDF.addActionListener(e -> {
            exportarPDF();
        });

        // "Más Filtros" button click
        view.btnMoreFilters.addActionListener(e -> {
            mostrarFiltrosAvanzados();
        });

        // Combo box value changes reload data
        view.cbTimePeriod.addActionListener(e -> cargarDatos());
        view.cbCollaborator.addActionListener(e -> cargarDatos());

        // "Ver todas las categorías" label click
        view.lblViewAllCategories.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        view.lblViewAllCategories.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                view.CategoriasView dialog = new view.CategoriasView(view, true, ultimoGraficoData);
                dialog.setVisible(true);
            }
        });
    }

    private void mostrarFiltrosAvanzados() {
        javax.swing.JDialog dialog = new javax.swing.JDialog(view, "Filtros Avanzados", true);
        dialog.setLayout(new java.awt.GridLayout(6, 2, 10, 10));
        dialog.setSize(380, 260);
        dialog.setLocationRelativeTo(view);

        // Load categories and types
        service.IGastoService gService = new service.GastoService();
        
        dialog.add(new javax.swing.JLabel("  Categoría:"));
        javax.swing.JComboBox<ComboItem> cbCat = new javax.swing.JComboBox<>();
        cbCat.addItem(new ComboItem(0, "Todas las categorías"));
        try {
            gService.listarCategorias().forEach(cbCat::addItem);
        } catch (Exception e) {}
        // Select currently selected
        for (int i = 0; i < cbCat.getItemCount(); i++) {
            if (cbCat.getItemAt(i).getValue() == idCategoriaFiltro) {
                cbCat.setSelectedIndex(i);
                break;
            }
        }
        dialog.add(cbCat);

        dialog.add(new javax.swing.JLabel("  Tipo de Gasto:"));
        javax.swing.JComboBox<ComboItem> cbType = new javax.swing.JComboBox<>();
        cbType.addItem(new ComboItem(0, "Todos los tipos"));
        try {
            gService.listarTipoGastos().forEach(cbType::addItem);
        } catch (Exception e) {}
        for (int i = 0; i < cbType.getItemCount(); i++) {
            if (cbType.getItemAt(i).getValue() == idTipoGastoFiltro) {
                cbType.setSelectedIndex(i);
                break;
            }
        }
        dialog.add(cbType);

        dialog.add(new javax.swing.JLabel("  Monto Mínimo:"));
        javax.swing.JTextField txtMin = new javax.swing.JTextField(String.valueOf(montoMinFiltro));
        dialog.add(txtMin);

        dialog.add(new javax.swing.JLabel("  Monto Máximo:"));
        javax.swing.JTextField txtMax = new javax.swing.JTextField(montoMaxFiltro == 99999999 ? "" : String.valueOf(montoMaxFiltro));
        dialog.add(txtMax);

        javax.swing.JButton btnClear = new javax.swing.JButton("Limpiar Filtros");
        btnClear.addActionListener(e -> {
            idCategoriaFiltro = 0;
            idTipoGastoFiltro = 0;
            montoMinFiltro = 0;
            montoMaxFiltro = 99999999;
            dialog.dispose();
            cargarDatos();
        });
        dialog.add(btnClear);

        javax.swing.JButton btnApply = new javax.swing.JButton("Aplicar Filtros");
        btnApply.addActionListener(e -> {
            try {
                idCategoriaFiltro = ((ComboItem) cbCat.getSelectedItem()).getValue();
                idTipoGastoFiltro = ((ComboItem) cbType.getSelectedItem()).getValue();
                
                String minStr = txtMin.getText().trim();
                montoMinFiltro = minStr.isEmpty() ? 0 : Double.parseDouble(minStr);
                
                String maxStr = txtMax.getText().trim();
                montoMaxFiltro = maxStr.isEmpty() ? 99999999 : Double.parseDouble(maxStr);
                
                dialog.dispose();
                cargarDatos();
            } catch (NumberFormatException ex) {
                javax.swing.JOptionPane.showMessageDialog(dialog, "Los montos ingresados deben ser numéricos.", "Error de Validación", javax.swing.JOptionPane.ERROR_MESSAGE);
            }
        });
        dialog.add(btnApply);

        dialog.setVisible(true);
    }

    private void exportarPDF() {
        String colabName = (view.cbCollaborator.getSelectedItem() != null) 
            ? view.cbCollaborator.getSelectedItem().toString() 
            : "Todos";
        String periodName = (view.cbTimePeriod.getSelectedItem() != null)
            ? view.cbTimePeriod.getSelectedItem().toString()
            : "Todo el tiempo";

        List<String[]> budgetDetails = new ArrayList<>();
        
        for (DashboardGraficos g : ultimoGraficoData) {
            double gasto = g.getGasto();
            double limite = g.getLimite();
            int percent = (limite > 0) ? (int)((gasto * 100) / limite) : 0;
            double diff = gasto - limite;
            String status;
            if (diff > 0.009) {
                status = "Excedido";
            } else if (Math.abs(diff) <= 0.009 && limite > 0) {
                status = "Límite alcanzado";
            } else {
                status = "Al día";
            }
            budgetDetails.add(new String[]{
                g.getCategoria(),
                String.format("S/ %,.2f", g.getGasto()),
                String.format("S/ %,.2f", g.getLimite()),
                percent + "%",
                status
            });
        }

        try {
            util.PdfGenerator pdfGen = new util.PdfGenerator();
            byte[] pdfBytes = pdfGen.generatePdf(
                periodName, colabName,
                view.lblCardIncomeValue.getText(),
                view.lblCardExpensesValue.getText(),
                view.lblCardSavingsValue.getText(),
                view.lblCardBalanceValue.getText(),
                budgetDetails
            );

            javax.swing.JFileChooser fileChooser = new javax.swing.JFileChooser();
            fileChooser.setDialogTitle("Guardar Reporte PDF");
            fileChooser.setSelectedFile(new java.io.File("Reporte_Finanzas.pdf"));
            int userSelection = fileChooser.showSaveDialog(view);
            if (userSelection == javax.swing.JFileChooser.APPROVE_OPTION) {
                java.io.File fileToSave = fileChooser.getSelectedFile();
                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(fileToSave)) {
                    fos.write(pdfBytes);
                }
                javax.swing.JOptionPane.showMessageDialog(view, "Reporte PDF exportado exitosamente en:\n" + fileToSave.getAbsolutePath(), "Éxito", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Exception ex) {
            AppLogger.error("Error al generar reporte PDF desde Dashboard", ex);
            javax.swing.JOptionPane.showMessageDialog(view, "Error al generar el reporte PDF: " + ex.getMessage(), "Error", javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }

    private javax.swing.JPanel crearTarjetaGasto(DashboardGraficos gItem) {
        javax.swing.JPanel card = new javax.swing.JPanel();
        card.setBackground(Color.WHITE);
        card.setBorder(new javax.swing.border.MatteBorder(0, 0, 1, 0, new Color(234, 241, 255)));
        card.setPreferredSize(new java.awt.Dimension(530, 80));
        card.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        // Title (Category Name) - Left Aligned
        javax.swing.JLabel lblTitle = new javax.swing.JLabel(gItem.getCategoria());
        lblTitle.setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, 13));
        lblTitle.setForeground(new Color(11, 28, 48));
        card.add(lblTitle, new org.netbeans.lib.awtextra.AbsoluteConstraints(5, 5, 250, 18));

        // Description Subtitle - Left Aligned
        String desc = gItem.getDescripcion();
        if (desc == null || desc.isEmpty()) desc = "Presupuesto de la categoría";
        javax.swing.JLabel lblDesc = new javax.swing.JLabel("<html>" + desc + "</html>");
        lblDesc.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 10));
        lblDesc.setForeground(new Color(71, 85, 105));
        card.add(lblDesc, new org.netbeans.lib.awtextra.AbsoluteConstraints(5, 23, 300, 15));

        // Spent / Limit Value - Right Aligned
        javax.swing.JLabel lblVal = new javax.swing.JLabel(String.format("S/ %,.2f", gItem.getGasto()) + " / " + String.format("S/ %,.2f", gItem.getLimite()));
        lblVal.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
        lblVal.setForeground(new Color(15, 23, 42));
        lblVal.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        card.add(lblVal, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 5, 205, 18));

        // Progress Bar - Fills the middle width
        javax.swing.JProgressBar pb = new javax.swing.JProgressBar();
        pb.setBackground(new java.awt.Color(234, 241, 255));
        double gasto = gItem.getGasto();
        double limite = gItem.getLimite();
        int percent = (limite > 0) ? (int)((gasto * 100) / limite) : 0;
        double diff = gasto - limite;

        String statusText;
        java.awt.Color statusColor;
        java.awt.Color barColor;

        if (diff > 0.009) {
            statusText = "EXCEDIDO";
            statusColor = new java.awt.Color(186, 26, 26); // Rojo
            barColor = new java.awt.Color(186, 26, 26);
        } else if (Math.abs(diff) <= 0.009 && limite > 0) {
            statusText = "LÍMITE ALCANZADO";
            statusColor = new java.awt.Color(217, 119, 6); // Ámbar / Naranja (#D97706)
            barColor = new java.awt.Color(217, 119, 6);
        } else {
            statusText = "AL DIA";
            statusColor = new java.awt.Color(0, 108, 73);  // Verde
            barColor = new java.awt.Color(37, 99, 235);    // Azul
        }

        pb.setValue(Math.min(percent, 100));
        pb.setBorderPainted(false);
        pb.setForeground(barColor);
        card.add(pb, new org.netbeans.lib.awtextra.AbsoluteConstraints(5, 43, 520, 8));

        // Status - Left Aligned Bottom
        javax.swing.JLabel lblStatus = new javax.swing.JLabel(statusText);
        lblStatus.setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, 9));
        lblStatus.setForeground(statusColor);
        card.add(lblStatus, new org.netbeans.lib.awtextra.AbsoluteConstraints(5, 55, 150, 15));

        // Percent - Right Aligned Bottom
        javax.swing.JLabel lblPct = new javax.swing.JLabel(percent + "% utilizado");
        lblPct.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 10));
        lblPct.setForeground(new Color(71, 85, 105));
        lblPct.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        card.add(lblPct, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 55, 205, 15));

        return card;
    }

    private int getActiveUserId() {
        Usuario activeUser = Session.getInstance().getUsuarioActivo();
        if (activeUser != null) {
            return activeUser.getId();
        }
        try (java.sql.Connection conn = dao.ConexionDB.getConnection();
             java.sql.Statement stmt = conn.createStatement();
             java.sql.ResultSet rs = stmt.executeQuery("SELECT TOP 1 id FROM dbo.usuarios ORDER BY id ASC")) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception ignored) {}
        return 1009;
    }

    private String cleanEncoding(String text) {
        if (text == null) return null;
        return text.replace("\u00c1\u00a1", "\u00a1")
                   .replace("\u00c2\u00a1", "\u00a1")
                   .replace("\u00c3\u00a1", "\u00e1");
    }
}
