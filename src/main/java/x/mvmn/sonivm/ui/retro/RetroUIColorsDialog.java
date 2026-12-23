package x.mvmn.sonivm.ui.retro;

import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.event.ChangeListener;

/**
 * "Retro UI colors" dialog: one slider per {@link ColorAdjustment} parameter, initialized from the
 * service's current adjustment, plus a reset action. Changes apply live through
 * {@link SkinAdjustmentService#setColorAdjustment} on every slider event, so dragging previews in
 * the visible retro windows without rebuilding them. The dialog is non-modal, so window positions,
 * sizes and playback stay observable and undisturbed while adjusting.
 */
public class RetroUIColorsDialog extends JDialog {
	private static final long serialVersionUID = 1L;

	private final SkinAdjustmentService adjustmentService;
	private final JSlider hueSlider;
	private final JSlider saturationSlider;
	private final JSlider lightnessSlider;
	private final JSlider contrastSlider;
	private final JLabel hueValueLabel = new JLabel();
	private final JLabel saturationValueLabel = new JLabel();
	private final JLabel lightnessValueLabel = new JLabel();
	private final JLabel contrastValueLabel = new JLabel();
	private boolean resetting;

	public RetroUIColorsDialog(Frame owner, SkinAdjustmentService adjustmentService) {
		super(owner, "Retro UI colors", false);
		this.adjustmentService = adjustmentService;

		ColorAdjustment current = adjustmentService.current();
		hueSlider = buildSlider(ColorAdjustment.HUE_MIN, ColorAdjustment.HUE_MAX, current.getHueShift());
		saturationSlider = buildSlider(ColorAdjustment.SATURATION_MIN, ColorAdjustment.SATURATION_MAX, current.getSaturation());
		lightnessSlider = buildSlider(ColorAdjustment.LIGHTNESS_MIN, ColorAdjustment.LIGHTNESS_MAX, current.getLightness());
		contrastSlider = buildSlider(ColorAdjustment.CONTRAST_MIN, ColorAdjustment.CONTRAST_MAX, current.getContrast());

		setLayout(new GridBagLayout());
		addRow(0, "Hue", hueSlider, hueValueLabel);
		addRow(1, "Saturation", saturationSlider, saturationValueLabel);
		addRow(2, "Lightness", lightnessSlider, lightnessValueLabel);
		addRow(3, "Contrast", contrastSlider, contrastValueLabel);

		JButton resetButton = new JButton("Reset");
		resetButton.addActionListener(e -> onReset());
		GridBagConstraints resetConstraints = new GridBagConstraints();
		resetConstraints.gridx = 0;
		resetConstraints.gridy = 4;
		resetConstraints.gridwidth = 3;
		resetConstraints.insets = new Insets(8, 8, 8, 8);
		resetConstraints.anchor = GridBagConstraints.EAST;
		add(resetButton, resetConstraints);

		ChangeListener applyOnChange = e -> applyCurrent();
		hueSlider.addChangeListener(applyOnChange);
		saturationSlider.addChangeListener(applyOnChange);
		lightnessSlider.addChangeListener(applyOnChange);
		contrastSlider.addChangeListener(applyOnChange);

		updateValueLabels();
		pack();
		setLocationRelativeTo(owner);
	}

	private JSlider buildSlider(int min, int max, int value) {
		JSlider slider = new JSlider(min, max, value);
		slider.setPreferredSize(new Dimension(220, slider.getPreferredSize().height));
		return slider;
	}

	private void addRow(int row, String name, JSlider slider, JLabel valueLabel) {
		GridBagConstraints constraints = new GridBagConstraints();
		constraints.insets = new Insets(4, 8, 4, 8);
		constraints.gridx = 0;
		constraints.gridy = row;
		constraints.anchor = GridBagConstraints.WEST;
		add(new JLabel(name), constraints);

		constraints.gridx = 1;
		constraints.fill = GridBagConstraints.HORIZONTAL;
		constraints.weightx = 1;
		add(slider, constraints);

		constraints.gridx = 2;
		constraints.fill = GridBagConstraints.NONE;
		constraints.weightx = 0;
		add(valueLabel, constraints);
	}

	private void applyCurrent() {
		if (resetting) {
			return;
		}
		updateValueLabels();
		adjustmentService.setColorAdjustment(
				new ColorAdjustment(hueSlider.getValue(), saturationSlider.getValue(), lightnessSlider.getValue(),
						contrastSlider.getValue()));
	}

	private void onReset() {
		resetting = true;
		hueSlider.setValue(0);
		saturationSlider.setValue(0);
		lightnessSlider.setValue(0);
		contrastSlider.setValue(0);
		resetting = false;
		updateValueLabels();
		adjustmentService.setColorAdjustment(ColorAdjustment.identity());
	}

	private void updateValueLabels() {
		hueValueLabel.setText(String.valueOf(hueSlider.getValue()));
		saturationValueLabel.setText(String.valueOf(saturationSlider.getValue()));
		lightnessValueLabel.setText(String.valueOf(lightnessSlider.getValue()));
		contrastValueLabel.setText(String.valueOf(contrastSlider.getValue()));
	}
}
