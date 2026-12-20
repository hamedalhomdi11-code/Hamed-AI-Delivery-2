package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class RemoteConfigClientTest {
    @Test fun remoteWorkflowsAreLimitedToKnownSafeActions() {
        val rows=listOf(
            mapOf("id" to "fit","action" to "fit_route","label_ar" to "اعرض","label_en" to "Fit"),
            mapOf("id" to "bad","action" to "execute_shell","label_ar" to "خطر","label_en" to "Unsafe"),
            mapOf("id" to "dashboard","action" to "show_dashboard","label_ar" to "لوحة","label_en" to "Dashboard"),
            mapOf("id" to "zoom","action" to "zoom_in","label_ar" to "تكبير","label_en" to "Zoom in")
        )
        val workflows=RemoteWorkflowPolicy.validate(rows)
        assertEquals(3,workflows.size)
        assertEquals("fit_route",workflows[0].action)
        assertEquals("show_dashboard",workflows[1].action)
        assertEquals("zoom_in",workflows[2].action)
    }

    @Test fun safeDiagnosticSelfCheckIsAnAllowedRemoteWorkflow() {
        val workflow=RemoteWorkflowPolicy.validate(listOf(
            mapOf("id" to "selfcheck","action" to "diagnostic_self_check","label_ar" to "فحص","label_en" to "Self-check")
        ))
        assertEquals(1,workflow.size)
        assertEquals("diagnostic_self_check",workflow.first().action)
    }

    @Test fun economyModeReducesRemoteConfigPollingFrequency() {
        assertEquals(60*60*1000L,remoteConfigPollIntervalMillis(true))
        assertEquals(15*60*1000L,remoteConfigPollIntervalMillis(false))
    }

    @Test fun duplicateWorkflowIdsAreIgnored() {
        val rows=listOf(
            mapOf("id" to "same","action" to "fit_route","label_ar" to "أ","label_en" to "A"),
            mapOf("id" to "same","action" to "recenter_map","label_ar" to "ب","label_en" to "B")
        )
        assertEquals(1,RemoteWorkflowPolicy.validate(rows).size)
    }

    @Test fun signedConfigPayloadIsAcceptedAndTamperingIsRejected() {
        val token="device-token-for-test"
        val bytes="""{"schema_version":1,"config_version":2}""".toByteArray(Charsets.UTF_8)
        val payload=java.util.Base64.getEncoder().withoutPadding().encodeToString(bytes)
        val mac=Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(token.toByteArray(Charsets.UTF_8),"HmacSHA256"))
        val signature=mac.doFinal(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals(bytes.toList(),RemoteConfigClient.verifyHmacPayload(payload,signature,token)!!.toList())
        val changedSignature=signature.dropLast(1)+(if(signature.last()=='0') "1" else "0")
        assertNull(RemoteConfigClient.verifyHmacPayload(payload,changedSignature,token))
        assertNull(RemoteConfigClient.verifyHmacPayload("not-base64","00",token))
    }
}

    @Test fun validatesBoundedRemoteWorkflowSequences() {
        val rows=listOf(mapOf("id" to "map_review","action" to "fit_route","label_ar" to "راجع المسار","label_en" to "Review route","steps" to "fit_route,zoom_in,recenter_map"))
        val workflow=RemoteWorkflowPolicy.validate(rows).single()
        assertEquals(listOf("fit_route","zoom_in","recenter_map"),workflow.steps)
    }

    @Test fun rejectsUnsafeOrOversizedRemoteWorkflowSequences() {
        val unsafe=listOf(mapOf("id" to "unsafe","action" to "rollback_remote_experience","label_ar" to "استعادة","label_en" to "Rollback","steps" to "rollback_remote_experience,show_dashboard"))
        val oversized=listOf(mapOf("id" to "long","action" to "fit_route","label_ar" to "مسار","label_en" to "Route","steps" to "fit_route,zoom_in,zoom_out,recenter_map,show_dashboard,diagnostic_self_check"))
        assertTrue(RemoteWorkflowPolicy.validate(unsafe).isEmpty())
        assertTrue(RemoteWorkflowPolicy.validate(oversized).isEmpty())
    }
