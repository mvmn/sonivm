package x.mvmn.sonivm.ui.retro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;

import org.junit.jupiter.api.Test;

import x.mvmn.sonivm.ui.retro.rasterui.RasterFrameWindow;
import x.mvmn.sonivm.ui.retro.rasterui.RasterUITextComponent;

/**
 * Unit tests for {@link SkinUIColorApplier}: it must derive the adjusted color set from the raw
 * skin-derived colors and push it into the playlist table, the panel widgets, the frame window
 * background, the now-playing text and the {@link RetroUIPlaylistWindow.PlaylistColors} holder —
 * in place, without rebuilding anything. {@link RasterFrameWindow} and {@link RasterUITextComponent}
 * are mocked (real construction is not headless-safe); the table and labels are real lightweight
 * Swing components.
 */
class SkinUIColorApplierTest {

	private static final Color BASE_BACKGROUND = new Color(0x203040);
	private static final Color BASE_TEXT = new Color(0xE0D0C0);
	private static final Color BASE_PLAYLIST_TEXT = new Color(0x112233);
	private static final Color BASE_PLAYLIST_BACKGROUND = new Color(0x445566);
	private static final Color BASE_CURRENT_TRACK = new Color(0x778899);
	private static final Color BASE_SELECTION = new Color(0xAABBCC);

	private static RetroUIPlaylistWindow.PlaylistColors colors() {
		return RetroUIPlaylistWindow.PlaylistColors.builder().backgroundColor(BASE_BACKGROUND).textColor(BASE_TEXT)
				.currentTrackTextColor(BASE_CURRENT_TRACK).selectionBackgroundColor(BASE_SELECTION).build();
	}

	private static SkinUIColorApplier applier(JTable table, List<JComponent> panels, RasterFrameWindow frame,
			RasterUITextComponent text, RetroUIPlaylistWindow.PlaylistColors colors) {
		return new SkinUIColorApplier(BASE_BACKGROUND, BASE_TEXT, BASE_PLAYLIST_TEXT, BASE_PLAYLIST_BACKGROUND,
				BASE_CURRENT_TRACK, BASE_SELECTION, table, panels, frame, text, colors);
	}

	@Test
	void identityApplyKeepsBaseColors() {
		JTable table = new JTable(3, 4);
		JLabel label = new JLabel("x");
		RasterFrameWindow frame = mock(RasterFrameWindow.class);
		RasterUITextComponent text = mock(RasterUITextComponent.class);
		RetroUIPlaylistWindow.PlaylistColors colors = colors();

		applier(table, Arrays.asList(label, table), frame, text, colors).apply(ColorAdjustment.identity());

		assertEquals(BASE_PLAYLIST_BACKGROUND, table.getBackground());
		assertEquals(BASE_PLAYLIST_TEXT, table.getForeground());
		assertEquals(BASE_TEXT, table.getSelectionForeground());
		assertEquals(BASE_SELECTION, table.getSelectionBackground());
		assertEquals(BASE_PLAYLIST_TEXT, table.getGridColor());
		assertEquals(BASE_PLAYLIST_TEXT, table.getTableHeader().getBackground());
		assertEquals(BASE_PLAYLIST_BACKGROUND, table.getTableHeader().getForeground());
		assertEquals(BASE_PLAYLIST_BACKGROUND, label.getBackground());
		assertEquals(BASE_PLAYLIST_TEXT, label.getForeground());
		assertEquals(BASE_BACKGROUND, colors.getBackgroundColor());
		assertEquals(BASE_TEXT, colors.getTextColor());
		assertEquals(BASE_CURRENT_TRACK, colors.getCurrentTrackTextColor());
		assertEquals(BASE_SELECTION, colors.getSelectionBackgroundColor());
		verify(frame).setBackgroundColor(BASE_BACKGROUND);
		verify(text).setColors(BASE_BACKGROUND, BASE_TEXT);
	}

	@Test
	void adjustedApplyPushesAdjustedColors() {
		ColorAdjustment adjustment = new ColorAdjustment(120, -30, 20, 40);
		JTable table = new JTable(3, 4);
		JLabel label = new JLabel("x");
		RasterFrameWindow frame = mock(RasterFrameWindow.class);
		RasterUITextComponent text = mock(RasterUITextComponent.class);
		RetroUIPlaylistWindow.PlaylistColors colors = colors();

		applier(table, Arrays.asList(label, table), frame, text, colors).apply(adjustment);

		Color expectedBackground = SkinImageProcessor.adjustColor(BASE_BACKGROUND, adjustment);
		Color expectedText = SkinImageProcessor.adjustColor(BASE_TEXT, adjustment);
		Color expectedPlaylistText = SkinImageProcessor.adjustColor(BASE_PLAYLIST_TEXT, adjustment);
		Color expectedPlaylistBackground = SkinImageProcessor.adjustColor(BASE_PLAYLIST_BACKGROUND, adjustment);
		Color expectedCurrentTrack = SkinImageProcessor.adjustColor(BASE_CURRENT_TRACK, adjustment);
		Color expectedSelection = SkinImageProcessor.adjustColor(BASE_SELECTION, adjustment);

		assertEquals(expectedPlaylistBackground, table.getBackground());
		assertEquals(expectedPlaylistText, table.getForeground());
		assertEquals(expectedText, table.getSelectionForeground());
		assertEquals(expectedSelection, table.getSelectionBackground());
		assertEquals(expectedPlaylistText, table.getGridColor());
		assertEquals(expectedPlaylistText, table.getTableHeader().getBackground());
		assertEquals(expectedPlaylistBackground, table.getTableHeader().getForeground());
		assertEquals(expectedPlaylistBackground, label.getBackground());
		assertEquals(expectedPlaylistText, label.getForeground());
		assertEquals(expectedBackground, colors.getBackgroundColor());
		assertEquals(expectedText, colors.getTextColor());
		assertEquals(expectedCurrentTrack, colors.getCurrentTrackTextColor());
		assertEquals(expectedSelection, colors.getSelectionBackgroundColor());

		assertNotEquals(BASE_PLAYLIST_TEXT, table.getForeground()); // the adjustment was actually applied
		assertNotEquals(BASE_BACKGROUND, colors.getBackgroundColor());

		verify(frame).setBackgroundColor(expectedBackground);
		verify(text).setColors(expectedBackground, expectedText);
	}

	@Test
	void repeatedSameAdjustmentAppliesOnlyOnce() {
		JTable table = new JTable(3, 4);
		RasterFrameWindow frame = mock(RasterFrameWindow.class);
		RasterUITextComponent text = mock(RasterUITextComponent.class);
		RetroUIPlaylistWindow.PlaylistColors colors = colors();
		SkinUIColorApplier applier = applier(table, Arrays.asList(table), frame, text, colors);

		ColorAdjustment adjustment = new ColorAdjustment(60, 10, 0, 0);
		applier.apply(adjustment);
		applier.apply(adjustment); // equal value → no-op

		verify(frame, times(1)).setBackgroundColor(any());
		verify(text, times(1)).setColors(any(), any());
	}
}