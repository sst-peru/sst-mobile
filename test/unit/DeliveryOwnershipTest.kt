package pe.sst.app.requested.unit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.sst.app.domain.AccessPolicy

class DeliveryOwnershipTest {
    @Test fun operarioSoloPuedeConfirmarUnaEntregaPropia() {
        val operario = AccessPolicy(role = "OPERARIO", userId = 2)

        assertTrue(operario.canAcknowledge(workerId = 2))
        assertFalse(operario.canAcknowledge(workerId = 3))
        assertFalse(operario.canAcknowledge(workerId = null))
    }
}
