package org.gps.haiku.ui.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.gps.haiku.ui.Haiku;
import org.gps.haiku.ui.UIFrame;
import org.gps.haiku.ui.exceptions.TaskExecutionException;

import javax.swing.*;
import java.io.IOException;

/**
 *
 * Controls the workflow after the UI initialization is complete.
 *
 * @author leogps
 */
public class Controller {

    private static final Logger LOGGER = LogManager.getLogger(Controller.class);
    private final UIFrame uiFrame;

    public Controller(final UIFrame uiFrame) throws TaskExecutionException {
        this.uiFrame = uiFrame;
    }

    public void search(String ignoredSearchQuery) throws TaskExecutionException {
    }

    /**
     *
     * After UI init is complete, control is transferred to this method toe
     * further initialize content such as reading the library file.
     *
     */
    public void takeControl() throws TaskExecutionException, IOException {
    }

    public void handleFileOpenRequest() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        if (chooser.showOpenDialog(uiFrame) == JFileChooser.APPROVE_OPTION) {
            Haiku.playFile(chooser.getSelectedFile(), uiFrame);
        }
    }

    public void handleNetworkFileOpenRequest() {
        Haiku.handleNetworkFileOpenRequest(uiFrame);
    }
}
