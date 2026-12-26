import React from 'react';
import {Composition} from 'remotion';
import {Lesson, FPS} from './Lesson';

// one video per notes page: props = {id, topic, title, scenes:[{kind, heading, items, say, audio, frames}]}
export const Root = () => (
  <Composition
    id="Lesson"
    component={Lesson}
    fps={FPS}
    width={1280}
    height={720}
    durationInFrames={300}
    defaultProps={{id: '', topic: '', title: '', scenes: []}}
    calculateMetadata={({props}) => ({durationInFrames: Math.max(30, props.scenes.reduce((a, s) => a + s.frames, 0))})}
  />
);
