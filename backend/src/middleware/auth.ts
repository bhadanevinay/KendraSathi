import type { Request, Response, NextFunction } from 'express';
import type { Identity } from '../types/models.js';
import { ApiError } from '../utils/errors.js';
declare global {namespace Express {interface Request {identity:Identity;requestId:string}}}
export function authenticate(verify:(token:string)=>Promise<Identity>) {
  return async(req:Request,_res:Response,next:NextFunction)=>{
    try{const header=req.headers.authorization;if(!header?.startsWith('Bearer '))throw new Error();req.identity=await verify(header.slice(7));next();}
    catch{next(new ApiError(401,'UNAUTHENTICATED'));}
  };
}
