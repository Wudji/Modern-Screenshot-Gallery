package top.wudji.modernscreenshotgallery.edit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EditSessionTest {
    @Test
    void coalescesSliderChangesAndKeepsWorkerSnapshotStable() {
        var session = new EditSession();
        session.change(state -> state.adjust(0, 20), false);
        var snapshot = session.state();
        session.change(state -> state.adjust(0, 70), true);
        assertEquals(20, snapshot.adjustment(0));
        session.step(false);
        assertEquals(0, session.state().adjustment(0));
        session.step(true);
        assertEquals(70, session.state().adjustment(0));
        session.step(false);
        session.change(state -> state.adjust(0, -10), false);
        session.step(true);
        assertEquals(-10, session.state().adjustment(0));
    }
}
