package dev.rlcraftceaddons.ceqol.client;

/** Keep search results and categories in the same four slots even during live search. */
final class HomeLayout {
    final boolean twoColumns,quickRow,detailLine;
    final int width,height,rowsTop,cardHeight,footerTop;

    HomeLayout(int screenWidth,int screenHeight) {
        twoColumns=screenWidth>=320 && screenHeight>=224;
        width=Math.min(twoColumns?404:286,screenWidth-16);
        quickRow=twoColumns && screenHeight>=232;
        rowsTop=quickRow?80:twoColumns?70:77;
        detailLine=twoColumns && screenHeight>=248;
        int detailSpace=detailLine?15:0;
        cardHeight=Math.min(26,(screenHeight-rowsTop-52-detailSpace)/4);
        footerTop=rowsTop+4*cardHeight+3*4+9+detailSpace;
        height=footerTop+28;
    }
}
