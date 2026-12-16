package org.gps.haiku.vlcj.player;

import lombok.Getter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Dictionary;
import java.util.Hashtable;

public class VideoPlayerFrame extends JFrame {

    /**
     *
     */
    private static final long serialVersionUID = 8230628555951169075L;

    private static final Logger LOGGER = LogManager.getLogger(VideoPlayerFrame.class);

    protected final Canvas canvas;

    @Getter
    protected BasicPlayerControlPanel basicPlayerControlPanel;

    @Getter
    private JSlider seekbar;

    @Getter
    private final JLabel startTimeLabel = new JLabel("0:00");
    @Getter
    private final JLabel endTimeLabel = new JLabel("0:00");
    private static final int SEEKBAR_LABEL_BORDER_SPACING = 8;

    private JPanel bodyPanel;
    protected JPanel headerPanel;

    @Getter
    private JPanel videoPanel;

    @Getter
    protected JPanel footerPanel;
    private JProgressBar bufferingProgressBar;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public VideoPlayerFrame() {
        super("Video Screen");

        canvas = new Canvas();
        canvas.setBackground(Color.black);

        getFrameCanvas().addMouseListener(new MouseAdapter() {

            @Override
            public void mouseClicked(MouseEvent mouseEvent) {
                videoPanel.requestFocusInWindow();
            }

            @Override
            public void mousePressed(MouseEvent mouseEvent) {
                videoPanel.requestFocusInWindow();
            }

            @Override
            public void mouseReleased(MouseEvent mouseEvent) {
                videoPanel.requestFocusInWindow();
            }

            @Override
            public void mouseEntered(MouseEvent mouseEvent) {
                videoPanel.requestFocusInWindow();
            }

            @Override
            public void mouseExited(MouseEvent mouseEvent) {
                videoPanel.requestFocusInWindow();
            }
        });
        videoPanel.setFocusable(true);
        videoPanel.requestFocusInWindow();
        videoPanel.setLayout(new BorderLayout());
        videoPanel.add(canvas, BorderLayout.CENTER);

        startTimeLabel.setBorder(
            BorderFactory.createEmptyBorder(0,
                SEEKBAR_LABEL_BORDER_SPACING,
                0,
                SEEKBAR_LABEL_BORDER_SPACING
            )
        );
        endTimeLabel.setBorder(
            BorderFactory.createEmptyBorder(0,
                SEEKBAR_LABEL_BORDER_SPACING,
                0,
                SEEKBAR_LABEL_BORDER_SPACING
            )
        );
        seekbar.setSnapToTicks(true);
        Dictionary labelTable = new Hashtable();
        labelTable.put(0, startTimeLabel);
        labelTable.put(100, endTimeLabel);
        seekbar.setPaintLabels(true);
        seekbar.setLabelTable(labelTable);
        seekbar.setValue(0);

        bodyPanel.add(headerPanel, BorderLayout.NORTH);
        bodyPanel.add(videoPanel, BorderLayout.CENTER, 0);
        bodyPanel.add(footerPanel, BorderLayout.SOUTH);

        add(bodyPanel, BorderLayout.CENTER);

        // A player window must be disposed on close so windowClosed listeners
        // can release the media players owned by this window.
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(600, 480);
        setVisible(false);
        bufferingProgressBar.addChangeListener(changeEvent -> {
            if(bufferingProgressBar.getValue() == 100) {
                bufferingProgressBar.setString("Buffering complete.");
                bufferingProgressBar.setStringPainted(false);
            } else {
                bufferingProgressBar.setStringPainted(true);
                bufferingProgressBar.setString("Buffering... " + bufferingProgressBar.getValue() + "%");
            }
        });
    }

    public Canvas getFrameCanvas() {
        return canvas;
    }

    public void updateSeekbar() {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                getSeekbar().updateUI();
            }
        });
    }

    public void disableVideo() {
        setVisible(false);
        getVideoPanel().removeAll();
    }

    public void enableVideo(Canvas frameCanvas) {
        getVideoPanel().add(frameCanvas, BorderLayout.CENTER);
        setVisible(true);
    }

    public void setBufferingValue(Float bufferingValue) {
        bufferingProgressBar.setValue(bufferingValue.intValue());
    }
}
