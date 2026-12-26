import React from 'react';
import {Composition} from 'remotion';
import {Explainer} from './Explainer';

// one explainer video per notes page (style of the owner's reference "india-seaports.mp4")
export const Root = () => (
  <Composition id="Explainer" component={Explainer} fps={30} width={1920} height={1080} durationInFrames={300}
    defaultProps={{id: '', topic: '', title: '', scenes: []}}
    calculateMetadata={({props}) => ({durationInFrames: Math.max(30, props.scenes.reduce((a, s) => a + s.frames, 0))})} />
);
