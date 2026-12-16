package org.gps.haiku.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.formdev.flatlaf.FlatLightLaf;
import lombok.Getter;
import org.gps.haiku.db.ConfigPropertyDao;
import org.gps.haiku.db.DbManager;
import org.gps.haiku.db.DbManagerImpl;
import org.gps.haiku.db.model.ConfigProperty;
import org.gps.haiku.ui.config.AppConfiguration;
import org.gps.haiku.ui.controller.Controller;
import org.gps.haiku.ui.theme.UITheme;
import org.gps.haiku.utils.JavaVersionUtils;
import org.gps.haiku.utils.PropertyManager;
import org.gps.haiku.utils.log.LogUtils;
import org.gps.haiku.utils.ui.ApplicationExitHandler;
import org.gps.haiku.utils.ssl.HttpClientUtils;
import org.gps.haiku.vlcj.player.events.UIDropTarget;
import org.gps.haiku.vlcj.player.events.handler.NetworkFileOpenEventHandler;
import org.gps.haiku.ui.events.UIFrameEventListener;
import org.gps.haiku.ui.exceptions.TaskExecutionException;
import org.gps.haiku.ui.splash.SplashAnimator;
import org.gps.haiku.vlcj.VLCJUtils;
import org.gps.haiku.vlcj.player.HaikuPlayer;
import org.gps.haiku.vlcj.player.PlayerControlPanel;
import org.gps.haiku.vlcj.player.events.MediaPlayerEventListener;
import org.gps.haiku.vlcj.player.impl.HaikuPlayerImpl;
import org.gps.haiku.vlcj.player.playlist.PlaylistItem;
import org.gps.haiku.utils.OSInfo;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Created by leogps on 10/4/14.
 */
public class Haiku {

    private static final java.util.logging.Logger BASIC_LOGGER
            = java.util.logging.Logger.getLogger(Haiku.class.getName());

    static {
        try {
            LogUtils.checkAndInitLog4J();
        } catch (IOException e) {
            BASIC_LOGGER.log(Level.WARNING, "Error initializing log4j", e);
        }
    }

    private static final Logger LOGGER = LogManager.getLogger(Haiku.class);

    private static final ResourceBundle RESOURCE_BUNDLE = ResourceBundle.getBundle("ui");

    @Getter
    private static boolean vlcjInitSucceeded = false;

    private static HaikuPlayer haikuPlayer;
    private static final List<HaikuPlayer> players = new CopyOnWriteArrayList<>();
    private static PlayerControlPanel mainPlayerControlPanel;
    private static final AppConfiguration appConfiguration = new AppConfiguration();

    private static final DbManager DB_MANAGER = DbManagerImpl.getInstance();

    public static void main(String[] args) {
        if(args != null && args.length > 0) {
            LOGGER.debug("Arguments passed...");
            for(String arg : args) {
                LOGGER.debug(arg);
            }
            LOGGER.debug("End of args.");
        }
        appConfiguration.configure();

        try {
            DB_MANAGER.initialize();
        } catch (Exception e) {
            LOGGER.warn("Failed to initialize DB.", e);
        }

        LOGGER.debug("Adding shutdown hook...");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOGGER.info("Shut down initiated...");
            try {
                DB_MANAGER.shutdown();
            } catch (SQLException e) {
                BASIC_LOGGER.log(Level.INFO, e.getMessage());
            }

            LOGGER.info("Shutting down the application... GoodBye!");
            BASIC_LOGGER.log(Level.INFO, "Shutting down the application... GoodBye!");
        }));

        if(OSInfo.isOSMac()) {
            // take the menu bar off the jframe
            System.setProperty("apple.laf.useScreenMenuBar", "true");

            String name = RESOURCE_BUNDLE.getString("name");
            // set the name of the application menu item
            System.setProperty("com.apple.mrj.application.apple.menu.about.name", name);
            ImageIcon imageIcon = new ImageIcon(Objects.requireNonNull(Haiku.class.getClassLoader().getResource("images/haiku.png")));
            try {
                if (!JavaVersionUtils.isGreaterThan6()) {
                    Object instance = Class.forName("com.apple.eawt.Application").getMethod("getApplication").invoke(null);
                    Class.forName("com.apple.eawt.Application").getMethod("setDockIconImage", Image.class).invoke(instance, imageIcon.getImage());
                }
            } catch (Exception ex) {
                LOGGER.error(ex.getMessage(), ex);
            }
            try {
                if (!JavaVersionUtils.isGreaterThan6()) {
                    Class.forName("org.gps.haiku.macos.utils.MacOsUtils");
                }
                if (OSInfo.isOSMac() && Desktop.isDesktopSupported()) {
                    Desktop desktop = Desktop.getDesktop();
                    desktop.setQuitHandler((evt, res) -> {/*.do nothing.*/});
                }
            } catch (ClassNotFoundException e) {
                LOGGER.debug(e.getMessage(), e);
            }
        }
        enableTheming();
        final SplashAnimator splashAnimator = new SplashAnimator();

        /*
         * Create and display the form
         */
        try {
            splashAnimator.renderSplashFrame(10, "Checking VLC Engine...");
            LOGGER.debug("Checking VLC Engine...");
            vlcjInitSucceeded = VLCJUtils.isVlcInitSucceeded();
            splashAnimator.renderSplashFrame(15, "VLC Engine loaded successfully.");
        } catch(Exception | UnsatisfiedLinkError ex) {
            LOGGER.error("VLCJ initialization failed!!", ex);
            splashAnimator.renderSplashFrame(15, "VLC initialization failed.");
        }

        SwingUtilities.invokeLater(() -> {
            try {

                splashAnimator.renderSplashFrame(15, "Reading properties...");
                Map<String, String> configurationMap = PropertyManager.getConfigurationMap();

                splashAnimator.renderSplashFrame(20, "Logging properties...");
                LOGGER.debug("Dumping properties read: ");
                for(String keyObj : configurationMap.keySet()) {
                    LOGGER.debug("{}: {}", keyObj, configurationMap.get(keyObj));
                }

                splashAnimator.renderSplashFrame(20, "Initializing UI Frames...");
                final UIFrame uiFrame = new UIFrame();
                if (OSInfo.isOSMac()) {
                    uiFrame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
                    uiFrame.addWindowListener(new java.awt.event.WindowAdapter() {
                        @Override
                        public void windowClosing(java.awt.event.WindowEvent windowEvent) {
                            ApplicationExitHandler.handle(uiFrame);
                        }
                    });
                    if(!JavaVersionUtils.isGreaterThan6()) {
                        try {

                            Object instance = Class.forName("com.apple.eawt.Application").getMethod("getApplication").invoke(null);
                            Class.forName("com.apple.eawt.Application").getMethod("requestUserAttention", boolean.class).invoke(instance, true);
                        } catch (Exception ex) {
                            LOGGER.error(ex.getMessage(), ex);
                        }
                    }
                }

                uiFrame.setDropTarget(new UIDropTarget() {
                    @Override
                    public void onFilesDroppedEvent(List<File> fileList, DropTargetDropEvent dropTargetDropEvent) {
                        if (fileList.size() == 1) {
                            playFile(fileList.get(0), uiFrame);
                        } else {
                            getPlayer().playFiles(fileList);
                        }
                    }

                    @Override
                    public void onException(Exception e, DropTargetDropEvent dropTargetDropEvent) {
                        JOptionPane.showMessageDialog(uiFrame, "Action could not be performed at the moment, please see logs for more info.");
                    }
                });
                uiFrame.setState(Frame.MAXIMIZED_BOTH);
//                    if(OSInfo.isOSMac()) {
//                        try {
//                            Class.forName("com.apple.eawt.FullScreenUtilities").getMethod("setWindowCanFullScreen", Window.class, boolean.class)
//                                    .invoke(null, uiFrame, true);
//                        } catch (Exception ex) {
//                            LOG.error(ex.getMessage(), ex);
//                        }
//                    }

                splashAnimator.renderSplashFrame(25, "Initializing Controller...");
                final Controller controller = new Controller(uiFrame);

                // Initializing audio player on the UIFrame.
                if(isVlcjInitSucceeded()) {

                    splashAnimator.renderSplashFrame(35, "Initializing Media Player...");
                    try {
                        haikuPlayer = new HaikuPlayerImpl(uiFrame.getPlayerControlPanel());
                        haikuPlayer.setNetworkFileOpenRequestHandler(() -> handleNetworkFileOpenRequest(uiFrame));
                        mainPlayerControlPanel = uiFrame.getPlayerControlPanel();
                        players.add(haikuPlayer);

                        splashAnimator.renderSplashFrame(40, "Registering Media Player Event Listeners...");
                        controller.registerPlayerEventListener();

                        haikuPlayer.addMediaPlayerListener(new MediaPlayerEventListener() {
                            @Override
                            @SuppressWarnings("rawtypes")
                            public void playing(HaikuPlayer player, final PlaylistItem currentTrack) {
                                refreshMainPlaybackState();
                                uiFrame.getNowPlayingPanel().getTrackNameLabel().setText(currentTrack.getName());
                                uiFrame.getNowPlayingPanel().getTrackNameLabel().setToolTipText(currentTrack.getName());

                                uiFrame.getNowPlayingPanel().getTrackAlbumNameLabel().setText(currentTrack.getAlbum());
                                uiFrame.getNowPlayingPanel().getTrackAlbumNameLabel().setToolTipText(currentTrack.getAlbum());

                                uiFrame.getNowPlayingPanel().getTrackArtistNameLabel().setText(currentTrack.getArtist());
                                uiFrame.getNowPlayingPanel().getTrackArtistNameLabel().setToolTipText(currentTrack.getArtist());

                                new Thread(() -> uiFrame.getFileBrowserTree().attemptToShowInTree(currentTrack.getLocation())).start();
                            }

                            @Override
                            public void paused(HaikuPlayer player, String location) {
                                refreshMainPlaybackState();
                            }

                            @Override
                            public void stopped(HaikuPlayer player, String location) {
                                refreshMainPlaybackState();
                            }

                            @Override
                            public void finished(HaikuPlayer player, String location) {
                                LOGGER.debug("Play finished");
                                refreshMainPlaybackState();

                            }

                            @Override
                            public void onPlayProgressed() {

                            }
                        });

                    } catch(Exception | Error ex) {
                        vlcjInitSucceeded = false;
                        LOGGER.error("MediaPlayer Initialization failed.", ex);
                    }

                }

                splashAnimator.renderSplashFrame(50, "Registering UI Event Listeners...");
                uiFrame.addUIFrameEventListener(new UIFrameEventListener() {

                    @Override
                    public void onSearch(String searchQuery, UIFrame uiFrame) {
                        try {
                            controller.search(searchQuery);
                        } catch (TaskExecutionException ex) {
                            LOGGER.error(ex);
                            LOGGER.info("Error occurred when searching for Tracks.");
                        }
                    }

                    @Override
                    public void onFileOpenRequested() {
                        controller.handleFileOpenRequest();
                    }

                    @Override
                    public void onNetworkFileOpenRequested() {
                        controller.handleNetworkFileOpenRequest();
                    }
                });

                splashAnimator.renderSplashFrame(60, "Parsing assets...");
                controller.takeControl();

                splashAnimator.renderSplashFrame(95, "Showing UI...");
                uiFrame.getPlayerControlPanel().setVisible(isVlcjInitSucceeded());

                splashAnimator.renderSplashFrame(100, "Done.");
                splashAnimator.close();

                uiFrame.setVisible(true);
                uiFrame.toFront();

            } catch (final TaskExecutionException tee) {
                LOGGER.error(tee);
                LOGGER.info(UIFrame.ERROR_OCCURRED_MSG);
            } catch (IOException e) {
                LOGGER.error(e);
            }
        });
    }

    private static void enableTheming() {
        UITheme savedTheme = null;
        try {
            savedTheme = retrieveSavedUIThemeProperty();
        } catch (Exception ex) {
            LOGGER.warn("Could not retrieve saved theme", ex);
        }
        if (savedTheme != null) {
            LOGGER.info("Found saved theme: " + savedTheme.getName());
        } else {
            LOGGER.info("No saved theme found. Using default theme.");
            savedTheme = new UITheme();
            savedTheme.setName("Light Flat");
            savedTheme.setClassName("com.formdev.flatlaf.intellijthemes.FlatLightFlatIJTheme");
        }
        try {
            UIManager.setLookAndFeel( new FlatLightLaf() );
            Method method = Class.forName(savedTheme.getClassName()).getDeclaredMethod("setup");
            method.invoke(null);
        } catch (Exception e) {
            LOGGER.error(e.getMessage(), e);
            try {
                LOGGER.info("Falling back to system default look and feel...");
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ex) {
                LOGGER.error(ex.getMessage(), ex);
            }
        }
    }

    private static UITheme retrieveSavedUIThemeProperty() throws SQLException, IOException {
        ConfigPropertyDao configPropertyDao = fetchConfigPropertyDao();
        if(configPropertyDao == null) {
            return null;
        }

        ConfigProperty configProperty = configPropertyDao.findByKey("ui_theme");
        if (configProperty == null) {
            return null;
        }
        return new ObjectMapper().readValue(configProperty.getValue(), UITheme.class);
    }

    private static ConfigPropertyDao fetchConfigPropertyDao() {
        if(!DbManagerImpl.getInstance().isInitiated()) {
            return null;
        }
        return new ConfigPropertyDao(DbManagerImpl.getInstance().getConnection());
    }

    public static HaikuPlayer getPlayer() {
        return haikuPlayer;
    }

    public static void playFile(File file, Component owner) {
        if (file == null || haikuPlayer == null) {
            return;
        }
        if (!isVideoFile(file)) {
            haikuPlayer.play(file);
            return;
        }
        boolean hasCurrentMedia = players.stream().anyMatch(HaikuPlayer::hasCurrentTrack);
        if (!hasCurrentMedia) {
            haikuPlayer.play(file);
            return;
        }
        int choice = JOptionPane.showConfirmDialog(owner,
                "Play this video in a separate window at the same time?",
                "Play in Separate Window", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            haikuPlayer.play(file);
            return;
        }

        HaikuPlayer player = newHaikuPlayer();
        players.add(player);
        // The video frame owns this player's controls. The panel is retained
        // only for the player's internal seek and progress state.
        player.play(file);
    }

    private static HaikuPlayer newHaikuPlayer() {
        HaikuPlayer player = newHaikuPlayerWithControls();
        player.addMediaPlayerListener(new MediaPlayerEventListener() {
            @SuppressWarnings("rawtypes")
            public void playing(HaikuPlayer p, PlaylistItem track) {
                refreshMainPlaybackState();
            }
            public void paused(HaikuPlayer p, String location) {
                refreshMainPlaybackState();
            }
            public void stopped(HaikuPlayer p, String location) {
                refreshMainPlaybackState();
            }
            public void finished(HaikuPlayer p, String location) {
                refreshMainPlaybackState();
            }
            public void onPlayProgressed() { }
        });
        return player;
    }

    private static HaikuPlayer newHaikuPlayerWithControls() {
        PlayerControlPanel controls = new PlayerControlPanel();
        HaikuPlayer player = new HaikuPlayerImpl(controls);
        player.attachWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                LOGGER.info("Player window closed {}", player.getPlayerId());
                player.dispose();
                players.remove(player);
            }
        });
        player.registerPlayerControlEventListener(new org.gps.haiku.vlcj.player.events.PlayerControlEventListener() {
            public void playClicked() { player.togglePlayback(); }
            public void forwardClicked() { player.next(); }
            public void previousClicked() { player.previous(); }
            public void nowPlayingListToggled() { player.toggleNowPlayingList(); }
        });
        return player;
    }

    private static boolean isVideoFile(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return Stream.of(".avi", ".mkv", ".mov", ".mp4", ".m4v", ".mpeg", ".mpg",
                ".webm", ".wmv", ".flv", ".3gp", ".ts", ".m2ts").anyMatch(name::endsWith);
    }

    public static void handleNetworkFileOpenRequest(Component owner) {
        String location = HttpClientUtils.tryParse(new NetworkFileOpenEventHandler().handle());
        if (location == null) {
            return;
        }
        try {
            URL url = new URL(location);
            boolean hasCurrentMedia = players.stream().anyMatch(HaikuPlayer::hasCurrentTrack);
            if (!hasCurrentMedia) {
                haikuPlayer.play(url);
                return;
            }
            int choice = JOptionPane.showConfirmDialog(owner,
                    "Play this stream in a separate window at the same time?",
                    "Play in Separate Window", JOptionPane.YES_NO_OPTION);
            if (choice == JOptionPane.YES_OPTION) {
                HaikuPlayer player = newHaikuPlayer();
                players.add(player);
                player.play(url);
            } else {
                haikuPlayer.play(url);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(owner,
                    "Could not play the network stream. Error details: " + ex.getLocalizedMessage(),
                    "Error Occurred!", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void toggleAllPlayers() {
        boolean anyPlaying = players.stream().anyMatch(HaikuPlayer::isPlaying);
        for (HaikuPlayer player : players) {
            if (anyPlaying) player.pause(); else player.togglePlayback();
        }
        refreshMainPlaybackState();
    }

    private static void refreshMainPlaybackState() {
        if (mainPlayerControlPanel == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (players.stream().anyMatch(HaikuPlayer::isPlaying)) {
                mainPlayerControlPanel.setPlaying();
            } else {
                mainPlayerControlPanel.setPaused();
            }
        });
    }
}
