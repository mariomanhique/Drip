package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlin.math.sqrt
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfURL
import platform.SceneKit.SCNBox
import platform.SceneKit.SCNCamera
import platform.SceneKit.SCNCapsule
import platform.SceneKit.SCNCylinder
import platform.SceneKit.SCNGeometry
import platform.SceneKit.SCNGeometryElement
import platform.SceneKit.SCNGeometryPrimitiveTypeTriangles
import platform.SceneKit.SCNGeometrySource
import platform.SceneKit.SCNGeometrySourceSemanticTexcoord
import platform.SceneKit.SCNGeometrySourceSemanticVertex
import platform.SceneKit.SCNLightingModelLambert
import platform.SceneKit.SCNNode
import platform.SceneKit.SCNScene
import platform.SceneKit.SCNSphere
import platform.SceneKit.SCNVector3Make
import platform.SceneKit.SCNView
import platform.UIKit.UIColor
import platform.UIKit.UIImage

private const val CENTER_Y = 0.9f

// slot -> (y bottom, y top, half-width of the body ellipse, half-depth of the body ellipse, render order)
private class Layer(val y0: Float, val y1: Float, val a: Float, val zb: Float, val order: Int)

private val LAYERS = mapOf(
    "bottom" to Layer(0.08f, 0.95f, 0.2f, 0.1f, 1),
    "shoes" to Layer(0.0f, 0.13f, 0.17f, 0.09f, 2),
    "top" to Layer(0.9f, 1.5f, 0.205f, 0.13f, 3),
    "outer" to Layer(0.84f, 1.53f, 0.225f, 0.15f, 4),
)

@OptIn(ExperimentalForeignApi::class)
private fun FloatArray.toData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = (size * 4).toULong()) }

@OptIn(ExperimentalForeignApi::class)
private fun IntArray.toData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = (size * 4).toULong()) }

/** A curved sheet that hugs an elliptical body section in the middle and hangs flat past it (sleeves, trouser edges). */
@OptIn(ExperimentalForeignApi::class)
private fun sheet(halfW: Float, y0: Float, y1: Float, a: Float, zb: Float, front: Boolean): SCNGeometry {
    val cols = 48
    val verts = FloatArray((cols + 1) * 2 * 3)
    val uvs = FloatArray((cols + 1) * 2 * 2)
    for (i in 0..cols) {
        val t = i / cols.toFloat()
        val x = -halfW + 2 * halfW * t
        val r = (x / a).coerceIn(-1f, 1f)
        val z = (zb * sqrt(1f - r * r) + 0.004f) * (if (front) 1f else -1f)
        val u = if (front) t else 1f - t
        val top = i * 2
        val bot = i * 2 + 1
        verts[top * 3] = x; verts[top * 3 + 1] = y1 - CENTER_Y; verts[top * 3 + 2] = z
        verts[bot * 3] = x; verts[bot * 3 + 1] = y0 - CENTER_Y; verts[bot * 3 + 2] = z
        uvs[top * 2] = u; uvs[top * 2 + 1] = 0f
        uvs[bot * 2] = u; uvs[bot * 2 + 1] = 1f
    }
    val idx = IntArray(cols * 6)
    for (i in 0 until cols) {
        val t0 = i * 2; val b0 = t0 + 1; val t1 = t0 + 2; val b1 = t0 + 3
        idx[i * 6] = t0; idx[i * 6 + 1] = b0; idx[i * 6 + 2] = t1
        idx[i * 6 + 3] = t1; idx[i * 6 + 4] = b0; idx[i * 6 + 5] = b1
    }
    val n = (cols + 1) * 2L
    return SCNGeometry.geometryWithSources(
        listOf(
            SCNGeometrySource.geometrySourceWithData(verts.toData(), SCNGeometrySourceSemanticVertex, n, true, 3, 4, 0, 12),
            SCNGeometrySource.geometrySourceWithData(uvs.toData(), SCNGeometrySourceSemanticTexcoord, n, true, 2, 4, 0, 8),
        ),
        listOf(SCNGeometryElement.geometryElementWithData(idx.toData(), SCNGeometryPrimitiveTypeTriangles, (cols * 2).toLong(), 4)),
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun garmentNode(img: UIImage, l: Layer): SCNNode {
    val aspect = img.size.useContents { if (height > 0) (width / height).toFloat() else 1f }
    val halfW = ((l.y1 - l.y0) * aspect / 2f).coerceIn(0.1f, 0.6f)
    val group = SCNNode()
    listOf(true, false).forEach { front ->
        val g = sheet(halfW, l.y0, l.y1, l.a, l.zb, front)
        g.firstMaterial?.apply {
            diffuse.contents = img
            lightingModelName = SCNLightingModelLambert
            doubleSided = true
            writesToDepthBuffer = false
        }
        group.addChildNode(SCNNode.nodeWithGeometry(g).also { it.renderingOrder = l.order.toLong() })
    }
    return group
}

@OptIn(ExperimentalForeignApi::class)
private fun part(g: SCNGeometry, x: Float, y: Float, z: Float = 0f): SCNNode {
    g.firstMaterial?.apply {
        diffuse.contents = UIColor(red = 0.86, green = 0.83, blue = 0.79, alpha = 1.0)
        lightingModelName = SCNLightingModelLambert
    }
    return SCNNode.nodeWithGeometry(g).also { it.position = SCNVector3Make(x, y - CENTER_Y, z) }
}

@OptIn(ExperimentalForeignApi::class)
private fun buildBody(): SCNNode {
    val body = SCNNode().also { it.name = "body" }
    body.addChildNode(part(SCNSphere.sphereWithRadius(0.105), 0f, 1.63f))
    body.addChildNode(part(SCNCylinder.cylinderWithRadius(0.045, 0.12), 0f, 1.5f))
    body.addChildNode(part(SCNCapsule.capsuleWithCapRadius(0.15, 0.66), 0f, 1.2f).also { it.scale = SCNVector3Make(1.3f, 1f, 0.8f) })
    listOf(-1f, 1f).forEach { s ->
        body.addChildNode(part(SCNCapsule.capsuleWithCapRadius(0.045, 0.62), s * 0.3f, 1.2f).also { it.eulerAngles = SCNVector3Make(0f, 0f, s * 0.08f) })
        body.addChildNode(part(SCNCapsule.capsuleWithCapRadius(0.075, 0.9), s * 0.1f, 0.5f))
        body.addChildNode(part(SCNBox.boxWithWidth(0.1, 0.06, 0.22, 0.02), s * 0.1f, 0.03f, 0.05f))
    }
    return body
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun Avatar3D(worn: Map<String, String?>, showBody: Boolean, modifier: Modifier) {
    val images = remember { mutableStateMapOf<String, UIImage?>() }
    LAYERS.keys.forEach { slot ->
        val url = worn[slot]
        LaunchedEffect(slot, url) {
            images[slot] = null
            if (url == null) return@LaunchedEffect
            images[slot] = withContext(Dispatchers.Default) {
                NSURL.URLWithString(url)?.let { NSData.dataWithContentsOfURL(it) }?.let { UIImage.imageWithData(it) }
            }
        }
    }
    val loaded = LAYERS.keys.associateWith { images[it] }
    UIKitView(
        factory = {
            SCNView(frame = CGRectZero.readValue()).apply {
                val s = SCNScene.scene()
                scene = s
                backgroundColor = UIColor.clearColor
                allowsCameraControl = true
                autoenablesDefaultLighting = true
                s.rootNode.addChildNode(buildBody())
                s.rootNode.addChildNode(SCNNode().also { it.name = "garments" })
                s.rootNode.addChildNode(
                    SCNNode().also {
                        it.camera = SCNCamera().apply { fieldOfView = 34.0 }
                        it.position = SCNVector3Make(0f, 0f, 3.4f)
                    },
                )
            }
        },
        modifier = modifier,
        update = { view ->
            val root = view.scene?.rootNode ?: return@UIKitView
            root.childNodeWithName("body", recursively = false)?.hidden = !showBody
            val garments = root.childNodeWithName("garments", recursively = false) ?: return@UIKitView
            garments.childNodes.forEach { (it as SCNNode).removeFromParentNode() }
            loaded.forEach { (slot, img) -> if (img != null) garments.addChildNode(garmentNode(img, LAYERS.getValue(slot))) }
        },
    )
}
