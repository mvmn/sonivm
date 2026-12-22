package x.mvmn.sonivm.ui.retro;

import java.awt.Color;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JTable;

import x.mvmn.sonivm.ui.retro.rasterui.RasterFrameWindow;
import x.mvmn.sonivm.ui.retro.rasterui.RasterUITextComponent;

/**
 * Re-applies the skin-derived text and background colors — those sampled from the skin's font
 * regions and read from the playlist INI — whenever the {@link ColorAdjustment} changes. Skin
 * imagery flows through {@link ImageAdjuster}s, but these colors are consumed by ordinary Swing
 * widgets, the playlist {@link RasterFrameWindow} background and the {@link RasterUITextComponent}
 * canvas, so they are transformed with {@link SkinImageProcessor#adjustColor} and pushed back into
 * their holders in place — no window is rebuilt and playback is undisturbed.
 * <p>
 * One instance is created per retro UI build. The factory registers it with
 * {@link SkinAdjustmentService#registerColorConsumer}, and the service drops it on
 * {@link SkinAdjustmentService#clear} when the build it serves is disposed, so a skin rebuild never
 * leaves a stale applier behind. All updates run on the EDT (the service is driven by the colors
 * dialog's slider listeners).
 */
public final class SkinUIColorApplier {

	private final Color baseBackgroundColor;
	private final Color baseTextColor;
	private final Color basePlaylistTextColor;
	private final Color basePlaylistBackgroundColor;
	private final Color baseCurrentTrackTextColor;
	private final Color baseSelectionBackgroundColor;

	private final JTable playlistTable;
	private final List<JComponent> playlistPanelComponents;
	private final RasterFrameWindow playlistWindow;
	private final RasterUITextComponent nowPlayingText;
	private final RetroUIPlaylistWindow.PlaylistColors playlistColors;

	private volatile ColorAdjustment lastApplied;

	public SkinUIColorApplier(Color baseBackgroundColor,
			Color baseTextColor,
			Color basePlaylistTextColor,
			Color basePlaylistBackgroundColor,
			Color baseCurrentTrackTextColor,
			Color baseSelectionBackgroundColor,
			JTable playlistTable,
			List<JComponent> playlistPanelComponents,
			RasterFrameWindow playlistWindow,
			RasterUITextComponent nowPlayingText,
			RetroUIPlaylistWindow.PlaylistColors playlistColors) {
		this.baseBackgroundColor = baseBackgroundColor;
		this.baseTextColor = baseTextColor;
		this.basePlaylistTextColor = basePlaylistTextColor;
		this.basePlaylistBackgroundColor = basePlaylistBackgroundColor;
		this.baseCurrentTrackTextColor = baseCurrentTrackTextColor;
		this.baseSelectionBackgroundColor = baseSelectionBackgroundColor;
		this.playlistTable = playlistTable;
		this.playlistPanelComponents = playlistPanelComponents;
		this.playlistWindow = playlistWindow;
		this.nowPlayingText = nowPlayingText;
		this.playlistColors = playlistColors;
	}

	/** Service callback: re-apply the colors for a new adjustment. */
	public void onAdjustmentChanged(ColorAdjustment adjustment) {
		apply(adjustment);
	}

	/**
	 * Computes the adjusted color set for {@code adjustment} and pushes it into every affected
	 * widget. A no-op when the adjustment equals the one last applied, so repeated notifications
	 * with an unchanged value do no work.
	 */
	public void apply(ColorAdjustment adjustment) {
		ColorAdjustment effective = adjustment != null ? adjustment : ColorAdjustment.identity();
		if (effective.equals(lastApplied)) {
			return;
		}
		lastApplied = effective;

		Color backgroundColor = SkinImageProcessor.adjustColor(baseBackgroundColor, effective);
		Color textColor = SkinImageProcessor.adjustColor(baseTextColor, effective);
		Color playlistTextColor = SkinImageProcessor.adjustColor(basePlaylistTextColor, effective);
		Color playlistBackgroundColor = SkinImageProcessor.adjustColor(basePlaylistBackgroundColor, effective);
		Color currentTrackTextColor = SkinImageProcessor.adjustColor(baseCurrentTrackTextColor, effective);
		Color selectionBackgroundColor = SkinImageProcessor.adjustColor(baseSelectionBackgroundColor, effective);

		for (JComponent component : playlistPanelComponents) {
			component.setBackground(playlistBackgroundColor);
			component.setForeground(playlistTextColor);
		}
		playlistTable.setGridColor(playlistTextColor);
		playlistTable.setSelectionBackground(selectionBackgroundColor);
		playlistTable.setSelectionForeground(textColor);
		playlistTable.getTableHeader().setBackground(playlistTextColor);
		playlistTable.getTableHeader().setForeground(playlistBackgroundColor);
		playlistTable.repaint();

		playlistWindow.setBackgroundColor(backgroundColor);
		nowPlayingText.setColors(backgroundColor, textColor);
		playlistColors.update(backgroundColor, textColor, currentTrackTextColor, selectionBackgroundColor);
	}
}