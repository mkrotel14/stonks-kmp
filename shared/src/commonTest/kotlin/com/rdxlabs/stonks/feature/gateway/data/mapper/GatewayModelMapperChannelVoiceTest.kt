package com.rdxlabs.stonks.feature.gateway.data.mapper

import com.rdxlabs.stonks.feature.gateway.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.gateway.data.dto.VoiceInfoDto
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GatewayModelMapperChannelVoiceTest {
    private fun dto(type: String, voice: VoiceInfoDto? = null) = ChannelDto(
        id = "channel-1",
        type = type,
        name = "cobet",
        server = "server-1",
        voice = voice,
    )

    @Test
    fun typedVoiceChannelsMapAsVoice() {
        assertTrue(GatewayModelMapper.channel(dto("VoiceChannel")).voice)
    }

    @Test
    fun textChannelsCarryingVoiceInformationMapAsVoice() {
        assertTrue(GatewayModelMapper.channel(dto("TextChannel", VoiceInfoDto(maxUsers = 10))).voice)
    }

    @Test
    fun plainTextChannelsDoNotMapAsVoice() {
        assertFalse(GatewayModelMapper.channel(dto("TextChannel")).voice)
    }
}
