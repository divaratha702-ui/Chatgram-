package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.audio.JavaAudioDeviceModule
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RendererCommon
import org.webrtc.RtpParameters
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class WebRtcCallManager(
    context: Context,
    private val isVideo: Boolean,
    private val onLocalOffer: (String) -> Unit,
    private val onLocalAnswer: (String) -> Unit,
    private val onIceCandidateGenerated: (String, Int, String) -> Unit
) {
    private val appContext = context.applicationContext
    val eglBase: EglBase? = runCatching { EglBase.create() }.getOrNull()

    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var remoteAudioTrack: AudioTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoSender: RtpSender? = null

    private var isRemoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()

    private val _connectionState = MutableStateFlow("Connecting")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    private val _hasRemoteVideo = MutableStateFlow(false)
    val hasRemoteVideo: StateFlow<Boolean> = _hasRemoteVideo.asStateFlow()

    private val _videoQualityLabel = MutableStateFlow(if (isVideo) "HD" else "")
    val videoQualityLabel: StateFlow<String> = _videoQualityLabel.asStateFlow()

    init {
        initializeFactory()
    }

    private fun initializeFactory() {
        runCatching {
            val initOptions = PeerConnectionFactory.InitializationOptions.builder(appContext)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(initOptions)

            val eglContext = eglBase?.eglBaseContext ?: return
            val stealthAudioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            audioDeviceModule = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioAttributes(stealthAudioAttributes)
                .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
                .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                        Log.w(TAG, "AudioRecord init notice: $errorMessage")
                    }
                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.w(TAG, "AudioRecord start notice ($errorCode): $errorMessage")
                    }
                    override fun onWebRtcAudioRecordError(errorMessage: String?) {
                        Log.w(TAG, "AudioRecord notice: $errorMessage")
                    }
                })
                .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                    override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                        Log.w(TAG, "AudioTrack init notice: $errorMessage")
                    }
                    override fun onWebRtcAudioTrackStartError(
                        errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.w(TAG, "AudioTrack start notice ($errorCode): $errorMessage")
                    }
                    override fun onWebRtcAudioTrackError(errorMessage: String?) {
                        Log.w(TAG, "AudioTrack notice: $errorMessage")
                    }
                })
                .createAudioDeviceModule()

            factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioDeviceModule)
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglContext))
                .createPeerConnectionFactory()

            val audioConstraints = MediaConstraints()
            audioSource = factory?.createAudioSource(audioConstraints)
            localAudioTrack = factory?.createAudioTrack("ARDAMSa0", audioSource)?.apply {
                setEnabled(true)
            }

            if (isVideo) {
                startLocalVideo(eglContext)
            }

            createPeerConnection()
        }.onFailure {
            Log.w(TAG, "WebRTC initialization fallback", it)
            _connectionState.value = "Audio fallback"
        }
    }

    private fun startLocalVideo(eglContext: EglBase.Context) {
        runCatching {
            val enumerator = Camera2Enumerator(appContext)
            val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
                ?: return
            val capturer = enumerator.createCapturer(deviceName, null) ?: return
            videoCapturer = capturer
            surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglContext)
            videoSource = factory?.createVideoSource(capturer.isScreencast)
            capturer.initialize(surfaceTextureHelper, appContext, videoSource?.capturerObserver)

            val supported = runCatching { enumerator.getSupportedFormats(deviceName) }.getOrNull().orEmpty()
            val prefersHd = supported.isEmpty() || supported.any { it.width >= HD_WIDTH && it.height >= HD_HEIGHT }
            val capturedHd = if (prefersHd) {
                runCatching {
                    capturer.startCapture(HD_WIDTH, HD_HEIGHT, HD_FPS)
                    true
                }.getOrElse {
                    Log.w(TAG, "HD 720p30 capture unavailable, falling back to 480p24", it)
                    false
                }
            } else {
                false
            }
            if (!capturedHd) {
                capturer.startCapture(FALLBACK_WIDTH, FALLBACK_HEIGHT, FALLBACK_FPS)
                _videoQualityLabel.value = "SD"
            } else {
                _videoQualityLabel.value = "HD"
            }

            localVideoTrack = factory?.createVideoTrack("ARDAMSv0", videoSource)?.apply {
                setEnabled(true)
                localRenderer?.let { addSink(it) }
            }
        }.onFailure {
            Log.w(TAG, "Camera capture unavailable", it)
        }
    }

    private fun configureHdVideoSender(sender: RtpSender?) {
        if (!isVideo || sender == null) return
        runCatching {
            val params = sender.parameters ?: return
            params.degradationPreference = RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION
            val targetMaxBitrate = if (_videoQualityLabel.value == "HD") HD_MAX_BITRATE_BPS else FALLBACK_MAX_BITRATE_BPS
            val targetMinBitrate = if (_videoQualityLabel.value == "HD") HD_MIN_BITRATE_BPS else FALLBACK_MIN_BITRATE_BPS
            val targetFps = if (_videoQualityLabel.value == "HD") HD_FPS else FALLBACK_FPS
            params.encodings?.forEach { encoding ->
                encoding.maxBitrateBps = targetMaxBitrate
                encoding.minBitrateBps = targetMinBitrate
                encoding.maxFramerate = targetFps
                encoding.scaleResolutionDownBy = 1.0
            }
            sender.parameters = params
        }.onFailure {
            Log.w(TAG, "Unable to apply HD bitrate parameters", it)
        }
    }

    private fun createPeerConnection() {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        val pc = factory?.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> _connectionState.value = "Connected (WebRTC)"
                    PeerConnection.IceConnectionState.DISCONNECTED,
                    PeerConnection.IceConnectionState.FAILED -> _connectionState.value = "Reconnecting…"
                    else -> Unit
                }
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    onIceCandidateGenerated(candidate.sdpMid ?: "", candidate.sdpMLineIndex, candidate.sdp)
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {
                stream?.audioTracks?.firstOrNull()?.let { audio ->
                    remoteAudioTrack = audio
                }
                val track = stream?.videoTracks?.firstOrNull() ?: return
                remoteVideoTrack = track
                remoteRenderer?.let { track.addSink(it) }
                _hasRemoteVideo.value = true
            }
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                when (val track = receiver?.track()) {
                    is VideoTrack -> {
                        remoteVideoTrack = track
                        remoteRenderer?.let { track.addSink(it) }
                        _hasRemoteVideo.value = true
                    }
                    is AudioTrack -> {
                        remoteAudioTrack = track
                    }
                }
            }
        }) ?: return

        localAudioTrack?.let { pc.addTrack(it, listOf("ARDAMS")) }
        videoSender = localVideoTrack?.let { pc.addTrack(it, listOf("ARDAMS")) }
        configureHdVideoSender(videoSender)
        peerConnection = pc
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localRenderer = renderer
        runCatching {
            val ctx = eglBase?.eglBaseContext ?: return
            renderer.init(ctx, null)
            renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(true)
            renderer.setZOrderMediaOverlay(true)
            localVideoTrack?.addSink(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteRenderer = renderer
        runCatching {
            val ctx = eglBase?.eglBaseContext ?: return
            renderer.init(ctx, null)
            renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            renderer.setEnableHardwareScaler(true)
            remoteVideoTrack?.addSink(renderer)
        }
    }

    fun setAudioMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
        audioDeviceModule?.setMicrophoneMute(muted)
    }

    fun setSpeakerLoud(loud: Boolean) {
        runCatching {
            remoteAudioTrack?.setVolume(if (loud) 1.0 else 0.22)
        }
    }

    fun setVideoEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun switchCamera() {
        runCatching {
            (videoCapturer as? CameraVideoCapturer)?.switchCamera(null)
        }
    }

    fun createAndSendOffer() {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        configureHdVideoSender(videoSender)
                    }
                }, desc)
                onLocalOffer(desc.description)
            }
        }, constraints)
    }

    fun setRemoteOfferAndCreateAnswer(offerSdp: String) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                isRemoteDescriptionSet = true
                flushPendingCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString()))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        desc ?: return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                configureHdVideoSender(videoSender)
                            }
                        }, desc)
                        onLocalAnswer(desc.description)
                    }
                }, constraints)
            }
        }, remoteDesc)
    }

    fun setRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                isRemoteDescriptionSet = true
                flushPendingCandidates()
                configureHdVideoSender(videoSender)
            }
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, sdp: String) {
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)
        if (isRemoteDescriptionSet) {
            peerConnection?.addIceCandidate(candidate)
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    private fun flushPendingCandidates() {
        val pc = peerConnection ?: return
        pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
        pendingRemoteCandidates.clear()
    }

    fun release() {
        runCatching {
            localVideoTrack?.let { track -> localRenderer?.let { track.removeSink(it) } }
            remoteVideoTrack?.let { track -> remoteRenderer?.let { track.removeSink(it) } }
            localRenderer?.release()
            remoteRenderer?.release()
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
            surfaceTextureHelper?.dispose()
            videoSource?.dispose()
            audioSource?.dispose()
            peerConnection?.close()
            peerConnection?.dispose()
            factory?.dispose()
            audioDeviceModule?.release()
            eglBase?.release()
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
    }

    private companion object {
        const val TAG = "WebRtcCallMgr"
        const val HD_WIDTH = 1280
        const val HD_HEIGHT = 720
        const val HD_FPS = 30
        const val HD_MAX_BITRATE_BPS = 2_500_000
        const val HD_MIN_BITRATE_BPS = 600_000
        const val FALLBACK_WIDTH = 640
        const val FALLBACK_HEIGHT = 480
        const val FALLBACK_FPS = 24
        const val FALLBACK_MAX_BITRATE_BPS = 1_000_000
        const val FALLBACK_MIN_BITRATE_BPS = 250_000
    }
}
