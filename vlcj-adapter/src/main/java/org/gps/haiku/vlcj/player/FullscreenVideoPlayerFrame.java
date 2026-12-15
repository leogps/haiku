package org.gps.haiku.vlcj.player;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;

/**
 * Created by leogps on 10/6/14.
 */
public class FullscreenVideoPlayerFrame extends VideoPlayerFrame {

    private static final Logger LOGGER = LogManager.getLogger(FullscreenVideoPlayerFrame.class);

    private static final int AUTO_HIDE_HEADER_FOOTER_TIME_MS = 5000;

    /** Fires on the Swing event thread. */
    private final Timer autoHideTimer =
            new Timer(AUTO_HIDE_HEADER_FOOTER_TIME_MS, e -> autoHide());

    private final KeyEventDispatcher keyDispatcher = event -> {
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() == this) {
            handleUserAttentionRequest();
        }
        return false; // don't consume it, so seek keys and Tab still work
    };

    private final AWTEventListener mouseActivityListener = event -> {
        int id = event.getID();
        if (id == MouseEvent.MOUSE_ENTERED || id == MouseEvent.MOUSE_EXITED) {
            return;
        }
        Object source = event.getSource();
        if (source instanceof Component
                && (source == this || SwingUtilities.isDescendingFrom((Component) source, this))) {
            handleUserAttentionRequest();
        }
    };

    public FullscreenVideoPlayerFrame() {
        super();
        //headerPanel.setVisible(false);
        setUndecorated(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        manager.removeKeyEventDispatcher(keyDispatcher); // avoid registering twice
        manager.addKeyEventDispatcher(keyDispatcher);

        Toolkit toolkit = Toolkit.getDefaultToolkit();
        toolkit.removeAWTEventListener(mouseActivityListener);
        toolkit.addAWTEventListener(mouseActivityListener,
                AWTEvent.MOUSE_EVENT_MASK
                        | AWTEvent.MOUSE_MOTION_EVENT_MASK
                        | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
    }

    @Override
    public void removeNotify() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyDispatcher);
        Toolkit.getDefaultToolkit().removeAWTEventListener(mouseActivityListener);
        autoHideTimer.stop();
        super.removeNotify();
    }

    private void handleUserAttentionRequest() {
        if (!getFooterPanel().isVisible()) {
            LOGGER.debug("Showing footer panel");
            getFooterPanel().setVisible(true);
        }
        reinitAutoHideLater();
    }

    protected void reinitAutoHideLater() {
        autoHideTimer.restart();
    }

    private void autoHide() {
        if (getSeekbar().getValueIsAdjusting()
                || basicPlayerControlPanel.getVolumeSlider().getValueIsAdjusting()) {
            return; // the timer repeats, so it will check again
        }
        LOGGER.debug("Autohiding controls");
        headerPanel.setVisible(false);
        getFooterPanel().setVisible(false);
        autoHideTimer.stop();
    }

    public void showSliderAndHideLater() {
        SwingUtilities.invokeLater(() -> {
            headerPanel.setVisible(true);
            getFooterPanel().setVisible(true);
            reinitAutoHideLater();
        });
    }

    public void drawPaused() {
        //getStatusPanel().drawPaused();
    }

    public void enableVideo(Canvas frameCanvas) {
        super.enableVideo(frameCanvas);
        getFrameCanvas().requestFocus();
        showSliderAndHideLater();
        LOGGER.debug("Enabled Fullscreen frame");
    }

    public void disableVideo() {
        super.disableVideo();
        // Queued behind any pending show, so the timer stays stopped.
        SwingUtilities.invokeLater(autoHideTimer::stop);
        LOGGER.debug("Disabled Fullscreen frame");
    }
}