import { loadFont } from "@remotion/fonts";
import { ThreeCanvas } from "@remotion/three";
import React, { useEffect, useMemo, useState } from "react";
import * as THREE from "three";
import { GLTFLoader } from "three/examples/jsm/loaders/GLTFLoader.js";
import {
  AbsoluteFill,
  continueRender,
  delayRender,
  Composition,
  Easing,
  Img,
  Series,
  interpolate,
  staticFile,
  useCurrentFrame,
} from "remotion";

// ponytail: every scene lives in this one file; split into a folder when a scene grows past a screen of code
loadFont({ family: "Flex", url: staticFile("flex.ttf"), weight: "100 1000" });

const FPS = 30;
const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;

/** 0 -> 1 with a little overshoot, starting at `at`. */
const usePop = (at: number) =>
  interpolate(useCurrentFrame(), [at, at + 22], [0, 1], {
    ...clamp,
    easing: Easing.bezier(0.34, 1.56, 0.64, 1),
  });

const Pop: React.FC<{
  at: number;
  style?: React.CSSProperties;
  children: React.ReactNode;
}> = ({ at, style, children }) => {
  const p = usePop(at);
  return (
    <div
      style={{
        position: "absolute",
        opacity: Math.min(1, p * 2),
        scale: 0.6 + 0.4 * p,
        ...style,
      }}
    >
      {children}
    </div>
  );
};

/** The real .glb model, turning. One full turn takes `period` seconds; `from` is the starting angle in turns. */
const Spin: React.FC<{ name: string; size: number; period?: number; from?: number; high?: number; style?: React.CSSProperties }> = ({
  name,
  size,
  period = 4.5,
  from = 0,
  high = 2.2,
  style,
}) => {
  const frame = useCurrentFrame();
  const [model, setModel] = useState<THREE.Object3D | null>(null);
  const [handle] = useState(() => delayRender(`load ${name}`));
  useEffect(() => {
    new GLTFLoader().load(staticFile(`glb/${name}.glb`), (g) => {
      // centre it and scale it to fit a 2-unit box, whatever size the artist made it
      const box = new THREE.Box3().setFromObject(g.scene);
      const c = box.getCenter(new THREE.Vector3());
      const k = 2 / Math.max(...box.getSize(new THREE.Vector3()).toArray());
      g.scene.position.set(-c.x * k, -c.y * k, -c.z * k);
      g.scene.scale.setScalar(k);
      setModel(g.scene);
      continueRender(handle);
    });
  }, [name, handle]);
  const camera = useMemo(() => ({ fov: 24, position: [0, high, 7] as [number, number, number] }), [high]);
  return (
    <div style={{ width: size, height: size, ...style }}>
      <ThreeCanvas width={size} height={size} camera={camera} gl={{ alpha: true }}>
        <group rotation={[0, (from + frame / FPS / period) * Math.PI * 2, 0]}>
          {model ? <primitive object={model} /> : null}
        </group>
      </ThreeCanvas>
    </div>
  );
};

type Look = { a: string; b: string; c: string; t1: string; t2: string };
const GREEN: Look = { a: "#dff0b4", b: "#ffe0c8", c: "#cdeaf0", t1: "#8aa64a", t2: "#5fb59a" };
const ORANGE: Look = { a: "#ffe6cc", b: "#fff3c4", c: "#ffd9d0", t1: "#e8843c", t2: "#e0b23a" };
const PURPLE: Look = { a: "#e2dcff", b: "#ffd9ef", c: "#d2e8ff", t1: "#8a6fe0", t2: "#d86fb8" };

/** White stays in charge: soft colour in the corners and a few doodles that drift. */
const Backdrop: React.FC<{ look: Look }> = ({ look }) => {
  const frame = useCurrentFrame();
  const drift = Math.sin(frame / 40) * 14;
  const blob = (color: string, s: React.CSSProperties): React.CSSProperties => ({
    position: "absolute",
    width: 620,
    height: 620,
    borderRadius: "50%",
    filter: "blur(110px)",
    opacity: 0.85,
    background: color,
    ...s,
  });
  return (
    <AbsoluteFill style={{ background: "#fff" }}>
      <div style={blob(look.a, { left: -280, top: -240 })} />
      <div style={blob(look.b, { right: -300, top: 380 })} />
      <div style={blob(look.c, { left: -300, bottom: -260 })} />
      <div style={blob(look.a, { right: -260, bottom: -200 })} />
      <svg
        width={1080}
        height={1920}
        viewBox="0 0 1080 1920"
        fill="none"
        strokeLinecap="round"
        style={{ position: "absolute", translate: `0px ${drift}px` }}
      >
        <path d="M120 560 l14 36 36 14 -36 14 -14 36 -14 -36 -36 -14 36 -14z" fill="#ffd36e" />
        <path d="M930 470 l10 26 26 10 -26 10 -10 26 -10 -26 -26 -10 26 -10z" fill="#ff9f7a" />
        <path d="M965 1040 l8 20 20 8 -20 8 -8 20 -8 -20 -20 -8 20 -8z" fill="#7cc7d6" />
        <path d="M70 1010 q22 -34 44 0 t44 0 t44 0" stroke="#8aa64a" strokeWidth={9} />
        <path d="M880 250 q18 -28 36 0 t36 0" stroke="#ffb59c" strokeWidth={8} />
        <path d="M96 300 l26 -16 M150 372 l8 -30 M905 800 l30 10 M992 720 l-10 28 M70 1240 l28 8 M1000 1180 l-24 18" stroke="#b8c4ff" strokeWidth={9} />
        <circle cx={200} cy={470} r={11} fill="#f6b8e0" />
        <circle cx={860} cy={640} r={9} fill="#cdef7a" />
        <circle cx={60} cy={760} r={8} fill="#ffd36e" />
      </svg>
    </AbsoluteFill>
  );
};

const Title: React.FC<{
  look: Look;
  top: string;
  bottom: string;
  style?: React.CSSProperties;
}> = ({ look, top, bottom, style }) => {
  const frame = useCurrentFrame();
  const line = (at: number): React.CSSProperties => ({
    opacity: interpolate(frame, [at, at + 14], [0, 1], clamp),
    translate: interpolate(frame, [at, at + 20], ["0px 50px", "0px 0px"], {
      ...clamp,
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    }),
  });
  return (
    <div
      style={{
        position: "absolute",
        left: 0,
        right: 0,
        top: 150,
        textAlign: "center",
        fontFamily: "Flex",
        fontSize: 124,
        lineHeight: 1,
        fontWeight: 800,
        letterSpacing: "-0.04em",
        fontVariationSettings: '"ROND" 100',
        color: "#1b1c15",
        ...style,
      }}
    >
      <div style={line(4)}>{top}</div>
      <div
        style={{
          ...line(12),
          background: `linear-gradient(90deg, ${look.t1}, ${look.t2})`,
          WebkitBackgroundClip: "text",
          color: "transparent",
          paddingBottom: 20,
        }}
      >
        {bottom}
      </div>
    </div>
  );
};

const shadow = "drop-shadow(0 30px 34px rgba(40, 40, 20, .18))";
const soft = "drop-shadow(0 18px 30px rgba(0, 0, 0, .16))";
const panel: React.CSSProperties = {
  borderRadius: 56,
  boxShadow: "0 24px 60px rgba(0, 0, 0, .16)",
  objectFit: "cover",
  objectPosition: "top",
};

const Brand: React.FC = () => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill>
      <Backdrop look={GREEN} />
      <Pop at={4} style={{ left: 290, top: 520 }}>
        <Img
          src={staticFile("panda.png")}
          style={{ width: 500, height: 500, borderRadius: 124, boxShadow: "0 24px 60px rgba(0,0,0,.14)" }}
        />
      </Pop>
      <div
        style={{
          position: "absolute",
          left: 0,
          right: 0,
          top: 1090,
          textAlign: "center",
          fontFamily: "Flex",
          fontWeight: 800,
          fontSize: 190,
          letterSpacing: "-0.04em",
          fontVariationSettings: '"ROND" 100',
          color: "#1b1c15",
          opacity: interpolate(frame, [12, 26], [0, 1], clamp),
        }}
      >
        Ponya
      </div>
      <div
        style={{
          position: "absolute",
          left: 0,
          right: 0,
          top: 1320,
          textAlign: "center",
          fontFamily: "Flex",
          fontWeight: 700,
          fontSize: 64,
          color: "#6f9a2f",
          opacity: interpolate(frame, [22, 36], [0, 1], clamp),
        }}
      >
        3D Widget Maker
      </div>
    </AbsoluteFill>
  );
};

const Alive: React.FC = () => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill>
      <Backdrop look={GREEN} />
      <Title look={GREEN} top="3D widgets" bottom="that feel alive" />
      <Pop at={8} style={{ left: 40, top: 360 }}>
        <Spin name="potion" size={1000} from={-0.08} style={{ filter: shadow, translate: `0px ${Math.sin(frame / 14) * 24}px` }} />
      </Pop>
      <Pop at={30} style={{ left: 80, top: 1330 }}>
        <Img src={staticFile("widgets/potion-clock-4x2.png")} style={{ width: 760, filter: soft, rotate: "-2deg" }} />
      </Pop>
      <Pop at={42} style={{ left: 740, top: 1230 }}>
        <Img src={staticFile("widgets/frog-battery-2x2.png")} style={{ width: 280, filter: soft, rotate: "6deg" }} />
      </Pop>
    </AbsoluteFill>
  );
};

const Moves: React.FC = () => {
  const frame = useCurrentFrame();
  // one jump every 1.5 s, like the app's own "jump" move
  const p = ((frame / FPS) % 1.5) / 1.5;
  const lift = p < 0.8 ? -170 * 4 * (p / 0.8) * (1 - p / 0.8) : 0;
  return (
    <AbsoluteFill>
      <Backdrop look={ORANGE} />
      <Title look={ORANGE} top="Stack moves" bottom="loop them" />
      <Pop at={8} style={{ left: 110, top: 400 }}>
        <Spin name="bunny" size={860} from={0.05} style={{ filter: shadow, translate: `0px ${lift}px` }} />
      </Pop>
      <Pop at={26} style={{ left: 90, top: 1040 }}>
        <Img src={staticFile("ui/motion.png")} style={{ ...panel, width: 900, height: 800 }} />
      </Pop>
    </AbsoluteFill>
  );
};

const Yours: React.FC = () => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill>
      <Backdrop look={PURPLE} />
      <Title look={PURPLE} top="Your 3D files" bottom="your photos" />
      <Pop at={8} style={{ left: 150, top: 330 }}>
        <Spin name="juice" size={860} style={{ filter: shadow, translate: `0px ${Math.sin(frame / 14) * 20}px` }} />
      </Pop>
      <Pop at={26} style={{ left: 140, top: 1060 }}>
        <Img src={staticFile("ui/models.png")} style={{ ...panel, width: 800, height: 730 }} />
      </Pop>
    </AbsoluteFill>
  );
};

// Three features and the name, nothing else.
export const Preview: React.FC = () => (
  <Series>
    <Series.Sequence durationInFrames={4.5 * FPS} name="Alive">
      <Alive />
    </Series.Sequence>
    <Series.Sequence durationInFrames={4.5 * FPS} name="Moves">
      <Moves />
    </Series.Sequence>
    <Series.Sequence durationInFrames={4.5 * FPS} name="Your files">
      <Yours />
    </Series.Sequence>
    <Series.Sequence durationInFrames={2.5 * FPS} name="End">
      <Brand />
    </Series.Sequence>
  </Series>
);

/** One model turning on a clear background: frames of this become the three-angle stills. */
const Turn: React.FC<{ name: string }> = ({ name }) => <Spin name={name} size={1400} period={3} />;

export const MyComposition = () => (
  <>
    <Composition id="Turn" component={Turn} defaultProps={{ name: "potion" }} durationInFrames={90} fps={FPS} width={1400} height={1400} />
  <Composition id="Preview" component={Preview} durationInFrames={16 * FPS} fps={FPS} width={1080} height={1920} />
  </>
);
