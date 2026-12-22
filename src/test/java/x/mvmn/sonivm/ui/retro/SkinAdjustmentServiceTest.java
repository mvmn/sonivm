package x.mvmn.sonivm.ui.retro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class SkinAdjustmentServiceTest {

	private static BufferedImage image() {
		return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
	}

	@Test
	void currentReflectsInitialAndUpdates() {
		ColorAdjustment initial = new ColorAdjustment(10, 20, 30, 40);
		SkinAdjustmentService service = new SkinAdjustmentService(initial);
		assertEquals(initial, service.current());

		ColorAdjustment next = new ColorAdjustment(-10, 0, 5, 100);
		service.setColorAdjustment(next);
		assertEquals(next, service.current());

		service.setColorAdjustment(null);
		assertTrue(service.current().isIdentity());
	}

	@Test
	void nullInitialBecomesIdentity() {
		assertTrue(new SkinAdjustmentService(null).current().isIdentity());
	}

	@Test
	void registerInitializesFromCurrentAndCounts() {
		SkinAdjustmentService service = new SkinAdjustmentService(new ColorAdjustment(15, 0, 0, 0));
		assertEquals(0, service.getAdjusterCount());
		ImageAdjuster adjuster = service.register(image(), null);
		assertEquals(1, service.getAdjusterCount());
		assertEquals(new ColorAdjustment(15, 0, 0, 0), adjuster.getParams());
	}

	@Test
	void changePropagatesToAllAdjustersAndFiresAllCallbacks() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger firstCallbacks = new AtomicInteger();
		AtomicInteger secondCallbacks = new AtomicInteger();
		ImageAdjuster first = service.register(image(), firstCallbacks::incrementAndGet);
		ImageAdjuster second = service.register(image(), secondCallbacks::incrementAndGet);

		ColorAdjustment next = new ColorAdjustment(120, -20, 10, 0);
		service.setColorAdjustment(next);

		assertEquals(next, first.getParams());
		assertEquals(next, second.getParams());
		assertEquals(1, firstCallbacks.get());
		assertEquals(1, secondCallbacks.get());
		assertEquals(next, service.current());
	}

	@Test
	void settingAnEqualValueDoesNotFireCallbacks() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger callbacks = new AtomicInteger();
		service.register(image(), callbacks::incrementAndGet);

		service.setColorAdjustment(ColorAdjustment.identity());
		assertEquals(0, callbacks.get());

		ColorAdjustment next = new ColorAdjustment(5, 5, 5, 5);
		service.setColorAdjustment(next);
		assertEquals(1, callbacks.get());

		service.setColorAdjustment(next); // equal again
		assertEquals(1, callbacks.get());
	}

	@Test
	void listenersAreNotifiedOnChange() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		List<ColorAdjustment> received = new ArrayList<>();
		service.addListener(received::add);

		ColorAdjustment next = new ColorAdjustment(1, 2, 3, 4);
		service.setColorAdjustment(next);
		assertEquals(1, received.size());
		assertEquals(next, received.get(0));
	}

	@Test
	void unregisterStopsNotifications() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger callbacks = new AtomicInteger();
		ImageAdjuster adjuster = service.register(image(), callbacks::incrementAndGet);

		service.unregister(adjuster);
		assertEquals(0, service.getAdjusterCount());

		service.setColorAdjustment(new ColorAdjustment(90, 0, 0, 0));
		assertEquals(0, callbacks.get());
	}

	@Test
	void clearRemovesAllAdjusters() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger callbacks = new AtomicInteger();
		service.register(image(), callbacks::incrementAndGet);
		service.register(image(), callbacks::incrementAndGet);

		service.clear();
		service.setColorAdjustment(new ColorAdjustment(90, 0, 0, 0));
		assertEquals(0, callbacks.get());
		assertEquals(0, service.getAdjusterCount());
	}

	@Test
	void colorConsumersAreNotifiedOnChange() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		List<ColorAdjustment> received = new ArrayList<>();
		service.registerColorConsumer(received::add);

		ColorAdjustment next = new ColorAdjustment(10, 20, 30, 40);
		service.setColorAdjustment(next);
		assertEquals(1, received.size());
		assertEquals(next, received.get(0));
	}

	@Test
	void clearRemovesColorConsumers() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger notifications = new AtomicInteger();
		service.registerColorConsumer(adjustment -> notifications.incrementAndGet());

		service.clear();
		service.setColorAdjustment(new ColorAdjustment(90, 0, 0, 0));
		assertEquals(0, notifications.get());
	}

	@Test
	void unregisteringAnAdjusterKeepsColorConsumers() {
		SkinAdjustmentService service = new SkinAdjustmentService(ColorAdjustment.identity());
		AtomicInteger notifications = new AtomicInteger();
		ImageAdjuster adjuster = service.register(image(), null);
		service.registerColorConsumer(adjustment -> notifications.incrementAndGet());

		service.unregister(adjuster);
		service.setColorAdjustment(new ColorAdjustment(45, 0, 0, 0));
		assertEquals(1, notifications.get());
	}
}
