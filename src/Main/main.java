/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package Main;

import dao.ConexionDB;
import util.AppLogger;
import util.UpdateChecker;
import view.LoginView;

public class main {
    public static void main(String[] args) {
        long startNanos = System.nanoTime();
        System.setProperty("aws.java.v1.disableDeprecationAnnouncement", "true");
        AppLogger.info("Iniciando Finandes (SGFP-JAVA) | Destino BD: " + ConexionDB.getActiveTargetSummary());
        if (!UpdateChecker.checkForUpdatesAtStartup()) {
            return;
        }
        LoginView login = new LoginView();
        login.setVisible(true);
        AppLogger.metric("Arranque de aplicación (LoginView visible)", System.nanoTime() - startNanos);
    }
}
