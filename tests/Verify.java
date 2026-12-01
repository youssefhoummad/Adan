package com.temzit.adan;
import java.nio.file.*; import java.util.*;
public class Verify { public static void main(String[] a) throws Exception {
  String[] nm={"fajr","sunrise","dhuhr","asr","maghrib","isha"};
  Map<String,int[]> mx=new TreeMap<>(); int[] all=new int[6]; double[] sum=new double[6]; int n=0;
  for (String l: Files.readAllLines(Paths.get(a[0]))) { String[] p=l.split(",");
    long[] m=PrayerCalc.utMinutes(Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]),Double.parseDouble(p[1]),Double.parseDouble(p[2]),Double.parseDouble(p[3]));
    int[] c=mx.computeIfAbsent(p[0],k->new int[6]);
    for(int i=0;i<6;i++){ int e=(int)Math.abs(Integer.parseInt(p[7+i])-(m[i]%1440)); c[i]=Math.max(c[i],e); all[i]=Math.max(all[i],e); sum[i]+=e; } n++; }
  for(Map.Entry<String,int[]> e:mx.entrySet()) System.out.println(e.getKey()+" max err "+Arrays.toString(e.getValue()));
  System.out.println("ALL max "+Arrays.toString(all)+" n="+n); StringBuilder s=new StringBuilder(); for(int i=0;i<6;i++) s.append(nm[i]+" mean "+String.format("%.2f",sum[i]/n)+"; "); System.out.println(s);
  int[] h=Hijri.fromGregorian(2026,10,13,0); System.out.println("hijri 2026-10-13 tabular: "+Arrays.toString(h)+" (ministry table: 1 Jumada I 1448 = month 5)");
  h=Hijri.fromGregorian(2025,5,29,0); System.out.println("hijri 2025-05-29: "+Arrays.toString(h)+" (ministry: 1 Dhul Hijja 1446 = month 12)");
  System.out.println("qibla Marrakech "+PrayerCalc.qibla(31.6342,-7.9999));
}}
