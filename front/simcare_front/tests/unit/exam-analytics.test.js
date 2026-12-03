import { describe, it, expect } from 'vitest';
import { summarize } from '../../src/features/exams/exam-analytics';
describe('exam analytics cohort',()=>{
 it('excludes pending scores and keeps genuine zero scores, merges dimensions across stages',()=>{
  const s=summarize({students:[{attemptId:'1',aiScoreStatus:'SUCCEEDED'},{attemptId:'2',aiScoreStatus:'PENDING'},{attemptId:'3',aiScoreStatus:'SUCCEEDED'}],items:[{attemptId:'1',id:'a',stage:0,dimension:'问诊',score:0,maxScore:5},{attemptId:'1',id:'b',stage:1,dimension:'问诊',score:3,maxScore:5},{attemptId:'2',id:'a',stage:0,dimension:'问诊',score:5,maxScore:5},{attemptId:'3',id:'a',stage:0,dimension:'问诊',score:5,maxScore:5}]});
  expect(s.students).toHaveLength(2);expect(s.dimensions[0].average).toBe(4);expect(s.dimensions[0].averageMax).toBe(7.5);expect(s.dimensions[0].lost).toBe(7);expect(s.rules[0].missed).toBe(1);
 });
 it('handles an empty exam without invented scores',()=>{expect(summarize({}).dimensions).toEqual([]);});
});

